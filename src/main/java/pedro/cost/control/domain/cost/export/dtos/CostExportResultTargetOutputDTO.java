package pedro.cost.control.domain.cost.export.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pedro.cost.control.domain.cost.export.enums.CostExportTargetStatus;

import java.math.BigDecimal;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class CostExportResultTargetOutputDTO {
    private Integer referenceYear;
    private Integer referenceMonth;
    /** CREATED, DUPLICATE ou SHARES_EXCEED_AMOUNT. */
    private CostExportTargetStatus status;
    /** Id do custo criado; nulo quando o mês foi ignorado. */
    private Long costId;
    /** Valor calculado para o mês de destino. */
    private BigDecimal amount;
}
