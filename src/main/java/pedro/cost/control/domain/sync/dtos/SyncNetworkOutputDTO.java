package pedro.cost.control.domain.sync.dtos;

import java.util.List;

public record SyncNetworkOutputDTO(
        List<String> addresses,
        int port,
        String apiPath
) {
}
