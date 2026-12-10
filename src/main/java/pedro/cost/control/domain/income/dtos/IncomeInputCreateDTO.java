package pedro.cost.control.domain.income.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pedro.cost.control.domain.contract.enums.ContractType;

import java.math.BigDecimal;
import java.time.LocalDate;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class IncomeInputCreateDTO {
    @NotBlank(message = "A descrição é obrigatória")
    private String description;

    @NotNull(message = "A data de referência é obrigatória")
    private LocalDate referenceDate;

    @NotNull(message = "O tipo de contrato é obrigatório")
    private ContractType contractType;

    @DecimalMin(value = "0.0", message = "O valor não pode ser negativo")
    private BigDecimal amount;

    @Min(value = 1, message = "Os dias úteis devem ser entre 1 e 31")
    @Max(value = 31, message = "Os dias úteis devem ser entre 1 e 31")
    private Integer businessDays;
}
