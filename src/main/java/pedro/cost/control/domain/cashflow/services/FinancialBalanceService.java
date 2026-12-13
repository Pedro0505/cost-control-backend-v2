package pedro.cost.control.domain.cashflow.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.domain.cashflow.dtos.BalanceSummaryOutputDTO;
import pedro.cost.control.domain.cashflow.dtos.MoneySummaryOutputDTO;
import pedro.cost.control.domain.cost.dtos.CostOutputDTO;
import pedro.cost.control.domain.income.services.IncomeService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class FinancialBalanceService {
    private final IncomeService incomeService;

    public BalanceSummaryOutputDTO calculateFinancialSummaryByMonth(List<CostOutputDTO> costs, Integer year, Integer month, Long userId) {
        BigDecimal income = costs.isEmpty()
                ? incomeService.getTotalIncomeByYearAndMonth(year, month, userId)
                : incomeService.findTotalIncomeByYearAndMonth(year, month, userId).orElse(BigDecimal.ZERO);

        return BalanceSummaryOutputDTO.builder()
                .moneySummary(buildMoneySummary(costs, income))
                .costs(costs)
                .build();
    }

    public MoneySummaryOutputDTO calculateMoneySummaryAllowingNoIncome(List<CostOutputDTO> costs, Integer year, Integer month, Long userId) {
        BigDecimal income = incomeService.findTotalIncomeByYearAndMonth(year, month, userId).orElse(BigDecimal.ZERO);

        return buildMoneySummary(costs, income);
    }

    private MoneySummaryOutputDTO buildMoneySummary(List<CostOutputDTO> costs, BigDecimal income) {
        BigDecimal expense = sum(costs, CostOutputDTO::getAmount);
        BigDecimal paidExpense = sum(costs.stream().filter(cost -> Boolean.TRUE.equals(cost.getPaid())).toList(), CostOutputDTO::getAmount);
        BigDecimal receivable = sum(costs, CostOutputDTO::getSharedAmount);
        BigDecimal receivablePending = sum(costs, CostOutputDTO::getPendingReimbursement);
        BigDecimal ownExpense = expense.subtract(receivable);

        return MoneySummaryOutputDTO.builder()
                .income(income)
                .expense(expense)
                .paidExpense(paidExpense)
                .unpaidExpense(expense.subtract(paidExpense))
                .balance(income.subtract(expense))
                .ownExpense(ownExpense)
                .receivable(receivable)
                .receivablePending(receivablePending)
                .projectedBalance(income.subtract(ownExpense))
                .build();
    }

    private static BigDecimal sum(List<CostOutputDTO> costs, Function<CostOutputDTO, BigDecimal> getter) {
        return costs.stream()
                .map(getter)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
