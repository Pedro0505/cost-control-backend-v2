package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SyncPjWorkDTO(
        @NotBlank String contractKey,
        @NotNull @Min(0) @Max(31) Integer businessDays
) {
}
