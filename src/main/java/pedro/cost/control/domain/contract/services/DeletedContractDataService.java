package pedro.cost.control.domain.contract.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.DeletedContractDataConflictException;
import pedro.cost.control.domain.contract.dtos.ContractValues;
import pedro.cost.control.domain.contract.dtos.DeletedContractSummaryDTO;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.PjMonthlyWork;
import pedro.cost.control.domain.contract.enums.ContractType;
import pedro.cost.control.domain.contract.enums.DeletedContractDataAction;
import pedro.cost.control.domain.contract.repositories.EmploymentContractRepository;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.income.entities.Income;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.domain.income.services.IncomeRecalculationService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DeletedContractDataService {

    private final EmploymentContractRepository employmentContractRepository;
    private final IncomeRepository incomeRepository;
    private final CostRepository costRepository;
    private final PjMonthlyWorkRepository pjMonthlyWorkRepository;
    private final IncomeRecalculationService incomeRecalculationService;

    public void softDelete(EmploymentContract contract, Long userId) {
        List<Income> incomes = incomeRepository.findAllByEmploymentContractId(contract.getId());

        List<EmploymentContract> otherActiveContracts = employmentContractRepository.findAllActiveByUserId(userId).stream()
                .filter(other -> !other.getId().equals(contract.getId()))
                .toList();

        List<Cost> costsToArchive = costRepository.findAllVisibleByUserId(userId).stream()
                .filter(cost -> {
                    YearMonth month = monthOf(cost);
                    return ContractPeriod.intersects(contract, month)
                            && otherActiveContracts.stream().noneMatch(other -> ContractPeriod.intersects(other, month));
                })
                .toList();

        if (incomes.isEmpty() && costsToArchive.isEmpty()) {
            pjMonthlyWorkRepository.deleteAll(pjMonthlyWorkRepository.findAllByEmploymentContractId(contract.getId()));
            employmentContractRepository.delete(contract);
            return;
        }

        contract.setDeletedAt(LocalDateTime.now());
        employmentContractRepository.save(contract);

        costsToArchive.forEach(cost -> cost.setArchivedWithContract(contract));
        costRepository.saveAll(costsToArchive);

        incomeRecalculationService.recalculatePercentageCosts(monthsOf(incomes), userId);
    }

    public List<EmploymentContract> findDeletedOverlapping(LocalDate initDate, LocalDate endDate, Long userId) {
        return employmentContractRepository.findAllDeletedByUserId(userId).stream()
                .filter(deleted -> ContractPeriod.overlaps(deleted.getInitDate(), deleted.getEndDate(), initDate, endDate))
                .toList();
    }

    public void ensureActionChosen(List<EmploymentContract> deletedContracts, DeletedContractDataAction action, ContractType newType) {
        if (deletedContracts.isEmpty()) {
            return;
        }

        if (action == null) {
            throw new DeletedContractDataConflictException(deletedContracts.stream().map(this::summarize).toList());
        }

        boolean hasDifferentType = deletedContracts.stream().anyMatch(deleted -> ContractValues.typeOf(deleted) != newType);
        if (action == DeletedContractDataAction.REUSE && hasDifferentType) {
            throw new BadRequestException("Só é possível reaproveitar os dados de um contrato excluído do mesmo tipo (" + newType + ")");
        }
    }

    public void resolve(List<EmploymentContract> deletedContracts, EmploymentContract target, DeletedContractDataAction action, Long userId) {
        Set<YearMonth> affectedMonths = new HashSet<>();

        for (EmploymentContract deleted : deletedContracts) {
            if (action == DeletedContractDataAction.DISCARD) {
                affectedMonths.addAll(discard(deleted));
            } else {
                affectedMonths.addAll(reuse(deleted, target));
            }
        }

        incomeRecalculationService.recalculatePercentageCosts(affectedMonths, userId);
    }

    public void discardDeletedSince(LocalDateTime since, Long userId) {
        employmentContractRepository.findAllDeletedByUserId(userId).stream()
                .filter(deleted -> !deleted.getDeletedAt().isBefore(since))
                .forEach(this::discard);
    }

    private Set<YearMonth> discard(EmploymentContract deleted) {
        List<Income> incomes = incomeRepository.findAllByEmploymentContractId(deleted.getId());
        Set<YearMonth> months = monthsOf(incomes);

        pjMonthlyWorkRepository.deleteAll(pjMonthlyWorkRepository.findAllByEmploymentContractId(deleted.getId()));
        incomeRepository.deleteAll(incomes);
        costRepository.deleteAll(costRepository.findAllArchivedWithContractId(deleted.getId()));
        employmentContractRepository.delete(deleted);

        return months;
    }

    private Set<YearMonth> reuse(EmploymentContract deleted, EmploymentContract target) {
        ContractValues previousValues = ContractValues.from(deleted);

        List<Income> incomesToReuse = incomeRepository.findAllByEmploymentContractId(deleted.getId()).stream()
                .filter(income -> ContractPeriod.contains(target, income.getReferenceDate()))
                .toList();
        Set<YearMonth> reusedMonths = monthsOf(incomesToReuse);

        incomesToReuse.forEach(income -> income.setEmploymentContract(target));
        incomeRepository.saveAll(incomesToReuse);

        List<PjMonthlyWork> workToReuse = pjMonthlyWorkRepository.findAllByEmploymentContractId(deleted.getId()).stream()
                .filter(work -> reusedMonths.contains(YearMonth.of(work.getReferenceYear(), work.getReferenceMonth())))
                .toList();
        workToReuse.forEach(work -> work.setEmploymentContract(target));
        pjMonthlyWorkRepository.saveAll(workToReuse);

        List<Cost> costsToRestore = costRepository.findAllArchivedWithContractId(deleted.getId()).stream()
                .filter(cost -> ContractPeriod.intersects(target, monthOf(cost)))
                .toList();
        costsToRestore.forEach(cost -> cost.setArchivedWithContract(null));
        costRepository.saveAll(costsToRestore);
        incomeRepository.flush();

        Set<YearMonth> affectedMonths = new HashSet<>(incomeRecalculationService.recalculateIncomes(incomesToReuse, previousValues, target));
        costsToRestore.forEach(cost -> affectedMonths.add(monthOf(cost)));

        boolean hasRemainingData = !incomeRepository.findAllByEmploymentContractId(deleted.getId()).isEmpty()
                || !costRepository.findAllArchivedWithContractId(deleted.getId()).isEmpty();
        if (!hasRemainingData) {
            pjMonthlyWorkRepository.deleteAll(pjMonthlyWorkRepository.findAllByEmploymentContractId(deleted.getId()));
            employmentContractRepository.delete(deleted);
        }

        return affectedMonths;
    }

    private DeletedContractSummaryDTO summarize(EmploymentContract deleted) {
        return new DeletedContractSummaryDTO(
                deleted.getId(),
                ContractValues.typeOf(deleted).name(),
                deleted.getInitDate(),
                deleted.getEndDate(),
                incomeRepository.findAllByEmploymentContractId(deleted.getId()).size(),
                costRepository.findAllArchivedWithContractId(deleted.getId()).size()
        );
    }

    private static YearMonth monthOf(Cost cost) {
        return YearMonth.of(cost.getMonthlyBalance().getReferenceYear(), cost.getMonthlyBalance().getReferenceMonth());
    }

    private static Set<YearMonth> monthsOf(List<Income> incomes) {
        Set<YearMonth> months = new HashSet<>();
        incomes.forEach(income -> months.add(YearMonth.from(income.getReferenceDate())));
        return months;
    }
}
