package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

/**
 * @param variationPercentage variação % do mês atual sobre o base (null quando o base é zero)
 */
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
