package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

public record MonthTotalsDTO(
        Integer year,
        Integer month,
        BigDecimal totalCost,
        BigDecimal totalIncome,
        BigDecimal incomeCommitmentPercentage
) {
}
