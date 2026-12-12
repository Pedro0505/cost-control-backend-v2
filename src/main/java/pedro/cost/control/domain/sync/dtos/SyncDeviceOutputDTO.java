package pedro.cost.control.domain.sync.dtos;

import java.time.LocalDateTime;

public record SyncDeviceOutputDTO(
        Long id,
        String name,
        LocalDateTime createdAt,
        LocalDateTime lastSeenAt
) {
}
