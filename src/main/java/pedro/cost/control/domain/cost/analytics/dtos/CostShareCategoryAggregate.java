package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

/**
 * Soma das partes de outras pessoas, agrupada pelas mesmas chaves de {@link CostCategoryAggregate}.
 * É subtraída dos totais para que a análise mostre apenas o que é do usuário.
 */
public record CostShareCategoryAggregate(
        Integer year,
        Integer month,
        Long costDescriptionId,
        Boolean paid,
        Boolean recurrent,
        BigDecimal total
) {
}
