package pedro.cost.control.domain.sync.dtos;

import java.time.LocalDateTime;

public record SyncInboxOutputDTO(
        String deviceName,
        LocalDateTime receivedAt,
        SyncPackageDTO data
) {
}
