package pedro.cost.control.domain.cost.category.dtos;

import java.math.BigDecimal;

public record PeriodDescriptionDTO(
        Long id,
        String name,
        BigDecimal total,
        BigDecimal percentageOfCategory,
        Long costCount
) {
}
