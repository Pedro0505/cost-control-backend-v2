package pedro.cost.control.domain.cost.category.dtos;

import java.math.BigDecimal;
import java.util.List;

public record CategoryPeriodAnalyticsOutputDTO(
        Integer startYear,
        Integer startMonth,
        Integer endYear,
        Integer endMonth,
        Integer monthCount,
        BigDecimal total,
        BigDecimal paid,
        BigDecimal pending,
        BigDecimal recurrent,
        BigDecimal income,
        BigDecimal incomePercentage,
        BigDecimal averagePerMonth,
        BigDecimal uncategorizedTotal,
        Long costCount,
        PeriodMonthDTO highestMonth,
        PeriodMonthDTO lowestMonth,
        List<PeriodMonthDTO> months,
        List<PeriodCategoryDTO> categories
) {
}
