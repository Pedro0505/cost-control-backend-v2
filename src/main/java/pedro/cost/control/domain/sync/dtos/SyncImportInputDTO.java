package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record SyncImportInputDTO(
        @NotNull @Valid SyncPackageDTO data,
        @NotNull @Valid List<SyncMonthRefDTO> months,
        boolean updateContracts,
        List<String> deleteContracts,
        @Valid List<SyncContractRenameDTO> renameContracts
) {
}
