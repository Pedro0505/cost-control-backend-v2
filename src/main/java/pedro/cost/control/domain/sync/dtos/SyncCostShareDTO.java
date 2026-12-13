package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SyncCostShareDTO(
        @NotBlank @Size(max = 255) String person,
        @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        boolean reimbursed
) {
}
