package pedro.cost.control.domain.sync.dtos;

public record SyncBackupDetailsOutputDTO(
        SyncPackageDTO before,
        SyncPackageDTO after
) {
}
