package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;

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
