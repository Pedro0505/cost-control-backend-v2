package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

public record CategoryBreakdownOutputDTO(
        Integer year,
        Integer month,
        BigDecimal totalCost,
        BigDecimal totalIncome,
        BigDecimal totalPaid,
        BigDecimal totalPending,
        BigDecimal recurrentTotal,
        BigDecimal nonRecurrentTotal,
        BigDecimal incomeCommitmentPercentage,
        Long categoryCount,
        List<CategoryShareDTO> categories
) {
}
