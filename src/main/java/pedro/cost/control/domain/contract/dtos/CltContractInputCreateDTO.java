package pedro.cost.control.domain.contract.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CltContractInputCreateDTO {
    @NotNull(message = "O salário líquido é obrigatório")
    @DecimalMin(value = "0.0", inclusive = false, message = "O salário líquido deve ser maior que zero")
    private BigDecimal netSalary;

    @NotNull(message = "O salário bruto é obrigatório")
    @DecimalMin(value = "0.0", inclusive = false, message = "O salário bruto deve ser maior que zero")
    private BigDecimal grossSalary;

    @NotNull(message = "A data de início é obrigatória")
    private LocalDate contractInitDate;

    private LocalDate contractEndDate;
}
