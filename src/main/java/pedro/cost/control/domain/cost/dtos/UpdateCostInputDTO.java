package pedro.cost.control.domain.cost.dtos;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.share.dtos.CostShareInputDTO;

import java.math.BigDecimal;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class UpdateCostInputDTO {
    /** Id de uma descrição existente do catálogo (escolhida no drop-down). Tem prioridade sobre {@code description}. */
    private Long costDescriptionId;

    /** Nome de uma descrição nova (ou existente, comparando sem diferenciar maiúsculas/espaços). Usado quando não há id. */
    @Size(max = 255, message = "A descrição deve ter no máximo 255 caracteres")
    private String description;

    @NotNull
    private CostCalculationType calculationType;

    private Long costCategoryId;

    @Size(max = 255, message = "O nome da categoria deve ter no máximo 255 caracteres")
    private String categoryName;

    private Boolean applyCategory;


    @NotNull
    @Min(value = 0, message = "O total mínimo é zero")
    private BigDecimal amount;

    @NotNull
    @Min(value = 0, message = "A porcentagem deve ser entre zero e cem")
    @Max(value = 100, message = "A porcentagem deve ser entre zero e cem")
    private BigDecimal percentage;

    @NotNull
    private Boolean recurrent;

    @NotNull
    private Boolean paid;

    /**
     * Partes do custo que pertencem a outras pessoas (o {@code amount} é o total pago).
     * Na atualização: {@code null} mantém as divisões atuais; lista vazia remove todas.
     */
    @Valid
    private List<CostShareInputDTO> shares;

    @AssertTrue(message = "Informe uma descrição existente (costDescriptionId) ou o nome de uma nova (description)")
    @JsonIgnore
    public boolean isDescriptionInformed() {
        return costDescriptionId != null || (description != null && !description.isBlank());
    }
}
