package pedro.cost.control.domain.income.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.domain.contract.dtos.ContractValues;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.PjMonthlyWork;
import pedro.cost.control.domain.contract.enums.ContractType;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.cost.services.PercentageCostRecalculationService;
import pedro.cost.control.domain.income.entities.Income;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.domain.salary.services.SalaryCalculationService;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class IncomeRecalculationService {

    private final IncomeRepository incomeRepository;
    private final PjMonthlyWorkRepository pjMonthlyWorkRepository;
    private final SalaryCalculationService salaryCalculationService;
    private final PercentageCostRecalculationService percentageCostRecalculationService;

    public Set<YearMonth> recalculateIncomes(List<Income> incomes, ContractValues previousValues, EmploymentContract targetContract) {
        ContractValues targetValues = ContractValues.from(targetContract);
        Set<YearMonth> affectedMonths = new HashSet<>();

        for (Income income : incomes) {
            Integer businessDays = findBusinessDays(targetContract, income);

            if (isAutomatic(income, previousValues, businessDays)) {
                income.setAmount(calculate(targetValues, businessDays));
                income.setManualAmount(false);
            }

            affectedMonths.add(YearMonth.from(income.getReferenceDate()));
        }

        incomeRepository.saveAll(incomes);
        return affectedMonths;
    }

    public void recalculatePercentageCosts(Collection<YearMonth> months, Long userId) {
        incomeRepository.flush();
        months.forEach(month -> percentageCostRecalculationService.recalculate(month.getYear(), month.getMonthValue(), userId));
    }

    public BigDecimal calculate(ContractValues values, Integer businessDays) {
        if (values.type() == ContractType.PJ && businessDays == null) {
            return null;
        }
        return salaryCalculationService.calculateSalary(values.toSummary(), businessDays);
    }

    private boolean isAutomatic(Income income, ContractValues previousValues, Integer businessDays) {
        if (income.getManualAmount() != null) {
            return !income.getManualAmount();
        }

        BigDecimal previousAutomaticAmount = calculate(previousValues, businessDays);
        return previousAutomaticAmount != null && previousAutomaticAmount.compareTo(income.getAmount()) == 0;
    }

    private Integer findBusinessDays(EmploymentContract contract, Income income) {
        return pjMonthlyWorkRepository.findByContractAndYearAndMonth(
                        contract.getId(),
                        income.getReferenceDate().getYear(),
                        income.getReferenceDate().getMonthValue()
                )
                .map(PjMonthlyWork::getBusinessDays)
                .orElse(null);
    }
}
