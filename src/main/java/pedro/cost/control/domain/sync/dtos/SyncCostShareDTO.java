package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SyncCostShareDTO(
        @NotBlank String person,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        boolean reimbursed
) {
}
