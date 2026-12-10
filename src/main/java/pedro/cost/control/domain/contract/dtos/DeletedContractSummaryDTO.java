package pedro.cost.control.domain.contract.dtos;

import java.time.LocalDate;

public record DeletedContractSummaryDTO(
        Long id,
        String contractType,
        LocalDate initDate,
        LocalDate endDate,
        int incomes,
        int costs
) {
}
