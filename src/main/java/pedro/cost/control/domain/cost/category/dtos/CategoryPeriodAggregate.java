package pedro.cost.control.domain.cost.category.dtos;

import java.math.BigDecimal;

public record CategoryPeriodAggregate(
        Integer year,
        Integer month,
        Long categoryId,
        String categoryName,
        Long costDescriptionId,
        String descriptionName,
        Boolean paid,
        Boolean recurrent,
        BigDecimal total,
        Long costCount
) {
    public CategoryPeriodAggregate withTotal(BigDecimal newTotal) {
        return new CategoryPeriodAggregate(year, month, categoryId, categoryName, costDescriptionId, descriptionName,
                paid, recurrent, newTotal, costCount);
    }
}
