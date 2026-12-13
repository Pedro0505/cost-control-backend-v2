package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

public record CategorySeriesDTO(
        Long costDescriptionId,
        String name,
        boolean others,
        BigDecimal total,
        BigDecimal monthlyAverage,
        List<BigDecimal> values
) {
}
