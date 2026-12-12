package pedro.cost.control.domain.cost.category.dtos;

import java.math.BigDecimal;

public record PeriodMonthDTO(
        Integer year,
        Integer month,
        BigDecimal total,
        BigDecimal income,
        BigDecimal incomePercentage,
        Long costCount
) {
}
