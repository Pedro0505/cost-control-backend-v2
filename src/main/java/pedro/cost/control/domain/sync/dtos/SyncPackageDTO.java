package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record SyncPackageDTO(
        @NotBlank String format,
        @NotNull Integer version,
        String source,
        String exportedAt,
        @NotNull @Valid List<SyncContractDTO> contracts,
        List<String> people,
        @Valid List<SyncCategoryDTO> categories,
        @NotNull @Valid List<SyncMonthDTO> months,
        @Valid List<SyncDeletedContractDTO> deletedContracts
) {
}
