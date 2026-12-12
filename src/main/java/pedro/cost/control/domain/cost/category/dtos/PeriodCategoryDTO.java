package pedro.cost.control.domain.cost.category.dtos;

import java.math.BigDecimal;
import java.util.List;

public record PeriodCategoryDTO(
        Long id,
        String name,
        boolean uncategorized,
        BigDecimal total,
        BigDecimal paid,
        BigDecimal pending,
        BigDecimal percentage,
        BigDecimal averagePerMonth,
        Long monthsWithCost,
        Long costCount,
        List<BigDecimal> monthly,
        List<PeriodDescriptionDTO> descriptions
) {
}
