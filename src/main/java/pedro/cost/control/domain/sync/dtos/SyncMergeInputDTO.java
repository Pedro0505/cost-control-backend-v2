package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record SyncMergeInputDTO(
        @NotNull @Valid SyncImportInputDTO computer,
        @NotNull @Valid SyncImportInputDTO device,
        @NotNull @Valid SyncPackageDTO deviceBase
) {
}
