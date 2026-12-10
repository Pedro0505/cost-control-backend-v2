package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

/**
 * Participação de uma categoria nos custos de um mês.
 *
 * @param shareOfCosts  % da categoria sobre o total de custos do mês (null se o total for zero)
 * @param shareOfIncome % da categoria sobre a renda do mês (null se não houver renda)
 */
public record CategoryShareDTO(
        Long costDescriptionId,
        String name,
        BigDecimal total,
        BigDecimal paidAmount,
        BigDecimal pendingAmount,
        BigDecimal recurrentAmount,
        BigDecimal nonRecurrentAmount,
        Long costCount,
        BigDecimal shareOfCosts,
        BigDecimal shareOfIncome
) {
}
