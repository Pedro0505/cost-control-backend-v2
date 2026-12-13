package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

public record CategoryMonthDTO(
        Integer year,
        Integer month,
        BigDecimal total,
        BigDecimal paidAmount,
        BigDecimal pendingAmount,
        BigDecimal shareOfMonthCosts
) {
}
