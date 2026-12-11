package pedro.cost.control.domain.cost.share.dtos;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class CostShareInputDTO {
    /** Id de uma pessoa existente do catálogo. Tem prioridade sobre {@code personName}. */
    private Long personId;

    /** Nome de uma pessoa nova (ou existente, comparando sem diferenciar maiúsculas/espaços). Usado quando não há id. */
    @Size(max = 255, message = "O nome da pessoa deve ter no máximo 255 caracteres")
    private String personName;

    @NotNull(message = "Informe o valor da parte da pessoa")
    @DecimalMin(value = "0.01", message = "O valor da parte deve ser maior que zero")
    private BigDecimal amount;

    /** Se a pessoa já devolveu o valor. Opcional; padrão {@code false}. */
    private Boolean reimbursed;

    @AssertTrue(message = "Informe uma pessoa existente (personId) ou o nome de uma nova (personName)")
    @JsonIgnore
    public boolean isPersonInformed() {
        return personId != null || (personName != null && !personName.isBlank());
    }
}
