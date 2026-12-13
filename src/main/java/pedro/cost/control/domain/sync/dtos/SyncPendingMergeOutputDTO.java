package pedro.cost.control.domain.sync.dtos;

import java.time.LocalDateTime;

public record SyncPendingMergeOutputDTO(
        LocalDateTime createdAt,
        SyncPackageDTO base,
        SyncImportInputDTO input
) {
}
