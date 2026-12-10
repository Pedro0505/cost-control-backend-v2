package pedro.cost.control.domain.cost.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class ImportCostRecurrentInputDTO {
    @NotNull(message = "O ano de origem é obrigatório")
    private Integer sourceReferenceYear;

    @NotNull(message = "O mês de origem é obrigatório")
    @Min(value = 1, message = "Os meses permitidos são entre 1-12")
    @Max(value = 12, message = "Os meses permitidos são entre 1-12")
    private Integer sourceReferenceMonth;

    @NotNull(message = "O ano de destino é obrigatório")
    private Integer targetReferenceYear;

    @NotNull(message = "O mês de destino é obrigatório")
    @Min(value = 1, message = "Os meses permitidos são entre 1-12")
    @Max(value = 12, message = "Os meses permitidos são entre 1-12")
    private Integer targetReferenceMonth;
}
