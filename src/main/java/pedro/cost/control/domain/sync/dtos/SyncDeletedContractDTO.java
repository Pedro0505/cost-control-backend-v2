package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SyncDeletedContractDTO(
        @NotBlank @Size(max = 100) String key,
        @Size(max = 100) String replacedBy
) {
}
