package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

public record CostCategoryAggregate(
        Integer year,
        Integer month,
        Long costDescriptionId,
        String name,
        Boolean paid,
        Boolean recurrent,
        BigDecimal total,
        Long costCount
) {
}
