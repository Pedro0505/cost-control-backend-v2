package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SyncContractDTO(
        @NotBlank String key,
        @NotBlank String type,
        @NotNull LocalDate initDate,
        LocalDate endDate,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 2) @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal hourlyRate,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 2) @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal grossSalary,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 13, fraction = 2) @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal netSalary
) {
}
