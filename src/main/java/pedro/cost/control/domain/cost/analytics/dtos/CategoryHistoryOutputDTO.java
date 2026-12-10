package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

/**
 * Histórico mensal de uma única categoria (drill-down ao clicar numa categoria).
 *
 * @param monthlyAverage         média considerando apenas os meses em que houve custo
 * @param averageOverPeriod      média considerando todos os meses do período (inclusive zerados)
 * @param highestMonth           mês de maior gasto (null se não houve custo)
 * @param lowestMonth            mês de menor gasto entre os meses com custo (null se não houve custo)
 */
public record CategoryHistoryOutputDTO(
        Long costDescriptionId,
        String name,
        BigDecimal total,
        BigDecimal monthlyAverage,
        BigDecimal averageOverPeriod,
        Long monthsWithCost,
        CategoryMonthDTO highestMonth,
        CategoryMonthDTO lowestMonth,
        List<CategoryMonthDTO> months
) {
}
