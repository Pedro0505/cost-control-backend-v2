package pedro.cost.control.config.errorHandler;

import pedro.cost.control.domain.contract.dtos.DeletedContractSummaryDTO;
import pedro.cost.control.domain.contract.enums.DeletedContractDataAction;

import java.util.List;

public record DeletedContractConflictResponse(
        String message,
        int status,
        long timestamp,
        String code,
        List<DeletedContractSummaryDTO> deletedContracts,
        List<DeletedContractDataAction> options
) {
}
