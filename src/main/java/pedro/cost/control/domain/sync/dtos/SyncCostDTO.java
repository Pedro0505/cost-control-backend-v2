package pedro.cost.control.domain.sync.dtos;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pedro.cost.control.domain.cost.enums.CostCalculationType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SyncCostDTO(
        @NotBlank @Size(max = 255) String description,
        @Size(max = 255) String category,
        @NotNull @DecimalMin("0") @Digits(integer = 13, fraction = 2) @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal percentage,
        @NotNull CostCalculationType calculationType,
        boolean paid,
        boolean recurrent,
        @NotNull @Valid List<SyncCostShareDTO> shares,
        LocalDate paymentDate
) {
}
