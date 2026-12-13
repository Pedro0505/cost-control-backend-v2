package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SyncIncomeDTO(
        @NotBlank @Size(max = 255) String description,
        @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 2) @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        @NotNull LocalDate referenceDate,
        String contractKey,
        Boolean manualAmount
) {
}
