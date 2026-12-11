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
public class CostExportPreviewTargetOutputDTO {
    private Integer referenceYear;
    private Integer referenceMonth;
    /** Renda total do mês de destino (base do cálculo percentual). */
    private BigDecimal targetIncome;
    /** Valor que o custo teria no mês de destino. */
    private BigDecimal amount;
    private BigDecimal sharedAmount;
    /** {@code amount - sharedAmount}. */
    private BigDecimal ownAmount;
    /** AVAILABLE, DUPLICATE ou SHARES_EXCEED_AMOUNT. */
    private CostExportTargetStatus status;
}
