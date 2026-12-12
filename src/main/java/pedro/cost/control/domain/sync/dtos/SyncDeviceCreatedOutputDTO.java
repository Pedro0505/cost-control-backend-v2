package pedro.cost.control.domain.sync.dtos;

public record SyncDeviceCreatedOutputDTO(
        SyncDeviceOutputDTO device,
        String token
) {
}
