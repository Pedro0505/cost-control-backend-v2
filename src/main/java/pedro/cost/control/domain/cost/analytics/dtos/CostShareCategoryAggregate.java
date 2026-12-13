package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

public record CostShareCategoryAggregate(
        Integer year,
        Integer month,
        Long costDescriptionId,
        Boolean paid,
        Boolean recurrent,
        BigDecimal total
) {
}
