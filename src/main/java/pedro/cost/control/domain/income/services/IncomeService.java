package pedro.cost.control.domain.income.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import pedro.cost.control.common.LegacyPageResponse;
import pedro.cost.control.common.YearMonthAmount;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.NotFoundException;
import pedro.cost.control.domain.calendar.services.BusinessDayService;
import pedro.cost.control.domain.contract.dtos.ContractValues;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.PjMonthlyWork;
import pedro.cost.control.domain.contract.enums.ContractType;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.contract.services.ContractPeriod;
import pedro.cost.control.domain.cost.services.PercentageCostRecalculationService;
import pedro.cost.control.domain.income.dtos.IncomeInputUpdateDTO;
import pedro.cost.control.domain.income.contexts.IncomeCreationContext;
import pedro.cost.control.domain.income.dtos.IncomeInputCreateDTO;
import pedro.cost.control.domain.income.dtos.IncomeOutputDTO;
import pedro.cost.control.domain.income.entities.Income;
import pedro.cost.control.domain.income.factories.IncomeCreationContextFactory;
import pedro.cost.control.domain.income.factories.IncomeFactory;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.security.CustomUserDetails;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class IncomeService {
    private final IncomeRepository incomeRepository;
    private final IncomeCreationContextFactory incomeCreationContextFactory;
    private final IncomeFactory incomeFactory;
    private final PjIncomeHandler pjIncomeHandler;
    private final PercentageCostRecalculationService percentageCostRecalculationService;
    private final IncomeRecalculationService incomeRecalculationService;
    private final PjMonthlyWorkRepository pjMonthlyWorkRepository;
    private final BusinessDayService businessDayService;

    @Transactional
    public void createIncome(IncomeInputCreateDTO dto, CustomUserDetails userDetails) {

        IncomeCreationContext context = incomeCreationContextFactory.create(dto, userDetails.getUser());

        pjIncomeHandler.createPjMonthlyWorkToIncome(context.getInput(), context.getContractSummary(), userDetails.getId());

        Income income = incomeFactory.create(context, userDetails.getUser());

        save(income);

        recalculatePercentageCostsOfIncomeMonth(income, userDetails.getId());
    }

    public Income findById(Long id, Long userId) {
        Optional<Income> optionalIncome = incomeRepository.findIncomeByIdAndUserId(id, userId);

        if (optionalIncome.isEmpty()) {
            throw new NotFoundException("Renda não encontrada");
        }

        return optionalIncome.get();
    }

    public IncomeOutputDTO getById(Long id, Long userId) {
        return incomeRepository.findOutputByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Renda não encontrada"));
    }

    @Transactional
    public IncomeOutputDTO update(Long id, IncomeInputUpdateDTO dto, Long userId) {
        Income income = findById(id, userId);
        EmploymentContract contract = income.getEmploymentContract();
        LocalDate newDate = dto.getReferenceDate();

        if (!YearMonth.from(newDate).equals(YearMonth.from(income.getReferenceDate()))) {
            throw new BadRequestException("Para mudar o mês da renda, exclua-a e crie uma nova");
        }

        if (!ContractPeriod.contains(contract, newDate)) {
            throw new BadRequestException("A data informada está fora do período do contrato da renda");
        }

        ContractValues contractValues = ContractValues.from(contract);
        Integer businessDays = null;

        if (contractValues.type() == ContractType.PJ) {
            businessDays = dto.getBusinessDays() != null
                    ? dto.getBusinessDays()
                    : businessDayService.businessDaysWorkedBefore(newDate);
            updatePjBusinessDays(contract, newDate, businessDays);
        }

        boolean manualAmount = dto.getAmount() != null && dto.getAmount().compareTo(BigDecimal.ZERO) > 0;

        income.setDescription(dto.getDescription());
        income.setReferenceDate(newDate);
        income.setManualAmount(manualAmount);
        income.setAmount(manualAmount ? dto.getAmount() : incomeRecalculationService.calculate(contractValues, businessDays));
        save(income);

        recalculatePercentageCostsOfIncomeMonth(income, userId);

        return getById(id, userId);
    }

    private void updatePjBusinessDays(EmploymentContract contract, LocalDate date, Integer businessDays) {
        PjMonthlyWork work = pjMonthlyWorkRepository.findByContractAndYearAndMonth(contract.getId(), date.getYear(), date.getMonthValue())
                .orElseThrow(() -> new NotFoundException("Registro de dias úteis da renda não encontrado"));
        work.setBusinessDays(businessDays);
        pjMonthlyWorkRepository.save(work);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        Income incomeToDelete = findById(id, userId);

        pjIncomeHandler.deletePjMonthlyWorkLinkedWithIncomeIfNecessary(incomeToDelete, userId);

        incomeRepository.delete(incomeToDelete);

        recalculatePercentageCostsOfIncomeMonth(incomeToDelete, userId);
    }

    private void recalculatePercentageCostsOfIncomeMonth(Income income, Long userId) {
        incomeRepository.flush();
        percentageCostRecalculationService.recalculate(
                income.getReferenceDate().getYear(),
                income.getReferenceDate().getMonthValue(),
                userId
        );
    }

    public void save(Income income) {
        incomeRepository.save(income);
    }

    public LegacyPageResponse<IncomeOutputDTO> getAllPageable(PageRequest pageable, Long userId) {
        Page<IncomeOutputDTO> pageResult = incomeRepository.findAllByUserId(userId, pageable);

        return new LegacyPageResponse<>(pageResult);
    }

    public Optional<BigDecimal> findTotalIncomeByYearAndMonth(Integer year, Integer month, Long userId) {
        return incomeRepository.sumAmountByMonth(year, month, userId);
    }

    public BigDecimal getTotalIncomeByYearAndMonth(Integer year, Integer month, Long userId) {
        return incomeRepository.sumAmountByMonth(year, month, userId)
                .orElseThrow(() -> new NotFoundException(String.format("Cadastre uma renda em %02d/%d antes de lançar gastos nesse mês", month, year)));
    }

    public List<YearMonthAmount> getTotalIncomeGroupedByMonth(YearMonth start, YearMonth end, Long userId) {
        return incomeRepository.sumAmountGroupedByMonth(
                start.getYear() * 100 + start.getMonthValue(),
                end.getYear() * 100 + end.getMonthValue(),
                userId
        );
    }
}
