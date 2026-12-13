package pedro.cost.control.domain.sync.dtos;

import java.time.LocalDateTime;

public record SyncBackupOutputDTO(
        Long id,
        LocalDateTime createdAt,
        String reason,
        int monthCount,
        int contractCount
) {
}
