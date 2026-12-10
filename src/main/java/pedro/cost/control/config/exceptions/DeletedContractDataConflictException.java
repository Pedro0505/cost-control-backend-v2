package pedro.cost.control.config.exceptions;

import lombok.Getter;
import pedro.cost.control.domain.contract.dtos.DeletedContractSummaryDTO;

import java.util.List;

@Getter
public class DeletedContractDataConflictException extends RuntimeException {
    private final List<DeletedContractSummaryDTO> deletedContracts;

    public DeletedContractDataConflictException(List<DeletedContractSummaryDTO> deletedContracts) {
        super("Existem dados de contratos excluídos neste período. Informe deletedDataAction=REUSE para reaproveitar "
                + "as rendas e custos ou deletedDataAction=DISCARD para apagá-los");
        this.deletedContracts = deletedContracts;
    }
}
