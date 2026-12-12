package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SyncContractDTO(
        @NotBlank String key,
        @NotBlank String type,
        @NotNull LocalDate initDate,
        LocalDate endDate,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal hourlyRate,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal grossSalary,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal netSalary
) {
}
