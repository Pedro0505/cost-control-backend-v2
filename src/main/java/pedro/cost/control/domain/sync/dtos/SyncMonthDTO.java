package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record SyncMonthDTO(
        @NotNull @Min(1900) @Max(9999) Integer year,
        @NotNull @Min(1) @Max(12) Integer month,
        @NotNull @Valid List<SyncIncomeDTO> incomes,
        @NotNull @Valid List<SyncCostDTO> costs,
        @NotNull @Valid List<SyncPjWorkDTO> pjWorks
) {
}
