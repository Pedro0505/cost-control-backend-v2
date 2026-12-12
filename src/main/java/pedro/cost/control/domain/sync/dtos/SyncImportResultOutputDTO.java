package pedro.cost.control.domain.sync.dtos;

public record SyncImportResultOutputDTO(
        int monthsReplaced,
        int contractsCreated,
        int contractsUpdated,
        int incomesImported,
        int costsImported,
        int peopleCreated,
        int categoriesCreated
) {
}
