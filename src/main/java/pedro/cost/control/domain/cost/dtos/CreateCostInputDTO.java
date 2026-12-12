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
public class CreateCostInputDTO {
    @Min(value = 1, message = "Os meses permitidos são entre 1-12")
    @Max(value = 12, message = "Os meses permitidos são entre 1-12")
    @NotNull
    private Integer referenceMonth;

    @NotNull
    private Integer referenceYear;

    /** Id de uma descrição existente do catálogo (escolhida no drop-down). Tem prioridade sobre {@code description}. */
    private Long costDescriptionId;

    /** Nome de uma descrição nova (ou existente, comparando sem diferenciar maiúsculas/espaços). Usado quando não há id. */
    @Size(max = 255, message = "A descrição deve ter no máximo 255 caracteres")
    private String description;

    @NotNull
    private Boolean recurrent;

    private Long costCategoryId;

    @Size(max = 255, message = "O nome da categoria deve ter no máximo 255 caracteres")
    private String categoryName;

    private Boolean applyCategory;


    @NotNull
    private Boolean paid;

    @NotNull
    private CostCalculationType calculationType;

    @NotNull
    @Min(value = 0, message = "A porcentagem deve ser entre zero e cem")
    @Max(value = 100, message = "A porcentagem deve ser entre zero e cem")
    private BigDecimal percentage;

    @NotNull
    @Min(value = 0, message = "O total mínimo é zero")
    private BigDecimal amount;

    /** Partes do custo que pertencem a outras pessoas (o {@code amount} é o total pago). Opcional. */
    @Valid
    private List<CostShareInputDTO> shares;

    @AssertTrue(message = "Informe uma descrição existente (costDescriptionId) ou o nome de uma nova (description)")
    @JsonIgnore
    public boolean isDescriptionInformed() {
        return costDescriptionId != null || (description != null && !description.isBlank());
    }
}
