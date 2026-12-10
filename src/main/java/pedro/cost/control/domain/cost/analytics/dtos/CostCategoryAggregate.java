package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

/**
 * Linha agregada de custos por mês, categoria, status de pagamento e recorrência.
 * É a base de todos os gráficos de custo por categoria.
 */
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
