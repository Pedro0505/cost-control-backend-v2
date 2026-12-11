package pedro.cost.control.domain.cost.export.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class ExportCostInputDTO {
    @NotNull(message = "O custo de origem é obrigatório")
    private Long costId;

    @NotEmpty(message = "Informe ao menos um mês de destino")
    @Size(max = 120, message = "É possível exportar para no máximo 120 meses por vez")
    private List<@Valid @NotNull ExportCostTargetInputDTO> targets;
}
