package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SyncMonthRefDTO(
        @NotNull Integer year,
        @NotNull @Min(1) @Max(12) Integer month
) {
}
