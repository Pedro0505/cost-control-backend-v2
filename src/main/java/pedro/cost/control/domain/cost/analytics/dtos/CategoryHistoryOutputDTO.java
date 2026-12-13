package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

public record CategoryHistoryOutputDTO(
        Long costDescriptionId,
        String name,
        BigDecimal total,
        BigDecimal monthlyAverage,
        BigDecimal averageOverPeriod,
        Long monthsWithCost,
        CategoryMonthDTO highestMonth,
        CategoryMonthDTO lowestMonth,
        List<CategoryMonthDTO> months
) {
}
