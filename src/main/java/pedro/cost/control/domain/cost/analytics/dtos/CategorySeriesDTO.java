package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

/**
 * Série de uma categoria ao longo do período.
 *
 * @param values  valores alinhados, posição a posição, com a lista {@code months} da resposta (zero quando não houve custo)
 * @param others  true na série agregada "Outros" (demais categorias fora do top)
 */
public record CategorySeriesDTO(
        Long costDescriptionId,
        String name,
        boolean others,
        BigDecimal total,
        BigDecimal monthlyAverage,
        List<BigDecimal> values
) {
}
