package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SyncIncomeDTO(
        @NotBlank String description,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        @NotNull LocalDate referenceDate,
        String contractKey,
        Boolean manualAmount
) {
}
