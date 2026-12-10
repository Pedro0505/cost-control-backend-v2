package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

/**
 * Comparação dos custos por categoria entre o mês atual e um mês base (padrão: mês anterior).
 * Categorias ordenadas pela maior diferença absoluta.
 */
public record CategoryComparisonOutputDTO(
        MonthTotalsDTO current,
        MonthTotalsDTO base,
        BigDecimal difference,
        BigDecimal variationPercentage,
        List<CategoryComparisonDTO> categories
) {
}
