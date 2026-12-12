package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import pedro.cost.control.domain.cost.enums.CostCalculationType;

import java.math.BigDecimal;
import java.util.List;

public record SyncCostDTO(
        @NotBlank String description,
        String category,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal percentage,
        @NotNull CostCalculationType calculationType,
        boolean paid,
        boolean recurrent,
        @NotNull @Valid List<SyncCostShareDTO> shares
) {
}
