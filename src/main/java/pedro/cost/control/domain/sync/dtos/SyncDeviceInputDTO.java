package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SyncDeviceInputDTO(
        @NotBlank @Size(max = 100) String name
) {
}
