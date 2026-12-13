package pedro.cost.control.domain.contract.services;

import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.common.LegacyPageResponse;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.ConflictException;
import pedro.cost.control.config.exceptions.NotFoundException;
import pedro.cost.control.domain.contract.dtos.CltContractInputCreateDTO;
import pedro.cost.control.domain.contract.dtos.ContractSummaryDTO;
import pedro.cost.control.domain.contract.dtos.ContractValues;
import pedro.cost.control.domain.contract.dtos.EmploymentContractOutputDTO;
import pedro.cost.control.domain.contract.dtos.PjContractInputCreateDTO;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.EmploymentContractClt;
import pedro.cost.control.domain.contract.entities.EmploymentContractPj;
import pedro.cost.control.domain.contract.enums.ContractType;
import pedro.cost.control.domain.contract.enums.DeletedContractDataAction;
import pedro.cost.control.domain.contract.repositories.EmploymentContractRepository;
import pedro.cost.control.domain.income.entities.Income;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.domain.income.services.IncomeRecalculationService;
import pedro.cost.control.domain.sync.services.SyncDeletedContractService;
import pedro.cost.control.domain.sync.services.SyncKeys;
import pedro.cost.control.domain.user.entities.User;
import pedro.cost.control.domain.user.repositories.UserRepository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class EmploymentContractService {

    private final EmploymentContractPjService employmentContractPjService;
    private final EmploymentContractCltService employmentContractCltService;
    private final EmploymentContractRepository employmentContractRepository;
    private final UserRepository userRepository;
    private final IncomeRepository incomeRepository;
    private final DeletedContractDataService deletedContractDataService;
    private final IncomeRecalculationService incomeRecalculationService;
    private final SyncDeletedContractService syncDeletedContractService;

    @Transactional
    public void addNewPjContract(PjContractInputCreateDTO dto, User user, DeletedContractDataAction action) {
        EmploymentContractPj contract = employmentContractPjService.createEmploymentContractPjObject(dto, user);
        addNewContract(contract, user.getId(), action);
    }

    @Transactional
    public void addNewCltContract(CltContractInputCreateDTO dto, User user, DeletedContractDataAction action) {
        EmploymentContractClt contract = employmentContractCltService.createEmploymentContractCltObject(dto, user);
        addNewContract(contract, user.getId(), action);
    }

    @Transactional
    public EmploymentContractOutputDTO updatePjContract(Long id, PjContractInputCreateDTO dto, Long userId, DeletedContractDataAction action) {
        EmploymentContract contract = findActiveContract(id, userId, ContractType.PJ);
        ContractValues previousValues = ContractValues.from(contract);

        validatePeriodChange(contract, dto.getContractInitDate(), dto.getContractEndDate(), userId, action);

        EmploymentContractPj pj = (EmploymentContractPj) Hibernate.unproxy(contract);
        pj.setHourlyRate(dto.getHourlyRate());

        return applyUpdate(contract, dto.getContractInitDate(), dto.getContractEndDate(), previousValues, userId, action);
    }

    @Transactional
    public EmploymentContractOutputDTO updateCltContract(Long id, CltContractInputCreateDTO dto, Long userId, DeletedContractDataAction action) {
        EmploymentContract contract = findActiveContract(id, userId, ContractType.CLT);
        ContractValues previousValues = ContractValues.from(contract);

        validatePeriodChange(contract, dto.getContractInitDate(), dto.getContractEndDate(), userId, action);

        EmploymentContractClt clt = (EmploymentContractClt) Hibernate.unproxy(contract);
        clt.setNetSalary(dto.getNetSalary());
        clt.setGrossSalary(dto.getGrossSalary());

        return applyUpdate(contract, dto.getContractInitDate(), dto.getContractEndDate(), previousValues, userId, action);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        userRepository.findByIdForUpdate(userId);
        EmploymentContract contract = employmentContractRepository.findActiveByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Contrato não encontrado"));

        syncDeletedContractService.recordDeletion(SyncKeys.contractKey(contract), contract.getUser());
        deletedContractDataService.softDelete(contract, userId);
    }

    public EmploymentContractOutputDTO getById(Long id, Long userId) {
        return employmentContractRepository.findOutputByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Contrato não encontrado"));
    }

    private void addNewContract(EmploymentContract newContract, Long userId, DeletedContractDataAction action) {
        LocalDate newInit = newContract.getInitDate();
        LocalDate newEnd = newContract.getEndDate();

        validateDates(newInit, newEnd);

        userRepository.findByIdForUpdate(userId);

        LocalDate closingDate = newInit.minusMonths(1).with(TemporalAdjusters.lastDayOfMonth());
        List<EmploymentContract> contractsToClose = new ArrayList<>();

        for (EmploymentContract existing : employmentContractRepository.findAllActiveByUserId(userId)) {
            LocalDate existingEnd = existing.getEndDate();

            boolean isOpenAndStartedBefore = existingEnd == null && existing.getInitDate().isBefore(newInit);
            if (isOpenAndStartedBefore && !closingDate.isBefore(existing.getInitDate())) {
                existingEnd = closingDate;
                contractsToClose.add(existing);
            }

            if (ContractPeriod.overlaps(existing.getInitDate(), existingEnd, newInit, newEnd)) {
                throw conflictWith(existing);
            }
        }

        for (EmploymentContract contract : contractsToClose) {
            boolean hasIncomesAfterClosing = incomeRepository.findAllByEmploymentContractId(contract.getId()).stream()
                    .anyMatch(income -> income.getReferenceDate().isAfter(closingDate));
            if (hasIncomesAfterClosing) {
                throw new ConflictException("O contrato " + ContractValues.typeOf(contract)
                        + " em aberto possui rendas depois de " + closingDate + " e não pode ser encerrado");
            }
        }

        List<EmploymentContract> deletedOverlapping = deletedContractDataService.findDeletedOverlapping(newInit, newEnd, userId);
        deletedContractDataService.ensureActionChosen(deletedOverlapping, action, ContractValues.typeOf(newContract));

        contractsToClose.forEach(contract -> {
            contract.setEndDate(closingDate);
            employmentContractRepository.save(contract);
        });

        employmentContractRepository.save(newContract);
        syncDeletedContractService.clear(SyncKeys.contractKey(newContract), userId);

        deletedContractDataService.resolve(deletedOverlapping, newContract, action, userId);
    }

    private void validatePeriodChange(EmploymentContract contract, LocalDate newInit, LocalDate newEnd, Long userId, DeletedContractDataAction action) {
        validateDates(newInit, newEnd);

        userRepository.findByIdForUpdate(userId);

        boolean hasIncomesOutsideNewPeriod = incomeRepository.findAllByEmploymentContractId(contract.getId()).stream()
                .map(Income::getReferenceDate)
                .anyMatch(date -> date.isBefore(newInit) || (newEnd != null && date.isAfter(newEnd)));
        if (hasIncomesOutsideNewPeriod) {
            throw new BadRequestException("Existem rendas deste contrato fora do novo período");
        }

        for (EmploymentContract other : employmentContractRepository.findAllActiveByUserId(userId)) {
            if (!other.getId().equals(contract.getId())
                    && ContractPeriod.overlaps(other.getInitDate(), other.getEndDate(), newInit, newEnd)) {
                throw conflictWith(other);
            }
        }

        List<EmploymentContract> deletedOverlapping = deletedContractDataService.findDeletedOverlapping(newInit, newEnd, userId);
        deletedContractDataService.ensureActionChosen(deletedOverlapping, action, ContractValues.typeOf(contract));
    }

    private EmploymentContractOutputDTO applyUpdate(
            EmploymentContract contract,
            LocalDate newInit,
            LocalDate newEnd,
            ContractValues previousValues,
            Long userId,
            DeletedContractDataAction action
    ) {
        List<EmploymentContract> deletedOverlapping = deletedContractDataService.findDeletedOverlapping(newInit, newEnd, userId);

        String previousKey = SyncKeys.contractKey(contract);
        contract.setInitDate(newInit);
        contract.setEndDate(newEnd);
        employmentContractRepository.save(contract);
        syncDeletedContractService.recordRename(previousKey, SyncKeys.contractKey(contract), contract.getUser());

        List<Income> incomes = incomeRepository.findAllByEmploymentContractId(contract.getId());
        Set<YearMonth> affectedMonths = incomeRecalculationService.recalculateIncomes(incomes, previousValues, contract);
        incomeRecalculationService.recalculatePercentageCosts(affectedMonths, userId);

        deletedContractDataService.resolve(deletedOverlapping, contract, action, userId);

        return getById(contract.getId(), userId);
    }

    private EmploymentContract findActiveContract(Long id, Long userId, ContractType expectedType) {
        EmploymentContract contract = employmentContractRepository.findActiveByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Contrato não encontrado"));

        if (ContractValues.typeOf(contract) != expectedType) {
            throw new BadRequestException("O contrato informado não é do tipo " + expectedType);
        }

        return contract;
    }

    private static void validateDates(LocalDate init, LocalDate end) {
        if (end != null && end.isBefore(init)) {
            throw new BadRequestException("A data final do contrato não pode ser anterior à data inicial");
        }
    }

    private static ConflictException conflictWith(EmploymentContract existing) {
        return new ConflictException("Já existe um contrato " + ContractValues.typeOf(existing) + " ativo para essa data");
    }

    public void save(EmploymentContract employmentContract) {
        employmentContractRepository.save(employmentContract);
    }

    public ContractSummaryDTO getOpenedEmploymentContract(LocalDate referenceDate, Long userId) {
        return employmentContractRepository.findOpenedEmploymentContract(referenceDate, userId)
                .orElseThrow(() -> new NotFoundException("Contrato ativo não encontrado"));
    }

    public LegacyPageResponse<EmploymentContractOutputDTO> getAllContractsPaged(PageRequest pageable, Long userId) {
        Page<EmploymentContractOutputDTO> employmentContract = employmentContractRepository.getAllContractsPaged(
                pageable, userId
        );

        return new LegacyPageResponse<>(employmentContract);
    }
}
