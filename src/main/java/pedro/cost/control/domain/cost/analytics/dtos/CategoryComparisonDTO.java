package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

public record CategoryComparisonDTO(
        Long costDescriptionId,
        String name,
        BigDecimal currentTotal,
        BigDecimal baseTotal,
        BigDecimal difference,
        BigDecimal variationPercentage,
        CategoryVariationStatus status
) {
}
