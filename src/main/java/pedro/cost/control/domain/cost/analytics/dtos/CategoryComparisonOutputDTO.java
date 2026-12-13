package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

public record CategoryComparisonOutputDTO(
        MonthTotalsDTO current,
        MonthTotalsDTO base,
        BigDecimal difference,
        BigDecimal variationPercentage,
        List<CategoryComparisonDTO> categories
) {
}
