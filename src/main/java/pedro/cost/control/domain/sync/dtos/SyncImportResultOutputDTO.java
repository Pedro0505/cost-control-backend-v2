package pedro.cost.control.domain.sync.dtos;

public record SyncImportResultOutputDTO(
        int monthsReplaced,
        int contractsCreated,
        int contractsUpdated,
        int contractsDeleted,
        int incomesImported,
        int costsImported,
        int peopleCreated,
        int categoriesCreated
) {
}
