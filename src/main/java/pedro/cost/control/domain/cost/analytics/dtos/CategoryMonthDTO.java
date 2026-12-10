package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

/**
 * @param shareOfMonthCosts % da categoria sobre todos os custos daquele mês (null se o mês não teve custos)
 */
public record CategoryMonthDTO(
        Integer year,
        Integer month,
        BigDecimal total,
        BigDecimal paidAmount,
        BigDecimal pendingAmount,
        BigDecimal shareOfMonthCosts
) {
}
