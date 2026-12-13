package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.constraints.NotBlank;

public record SyncContractRenameDTO(
        @NotBlank String from,
        @NotBlank String to
) {
}
