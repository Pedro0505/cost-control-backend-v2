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
    private BigDecimal targetIncome;
    private BigDecimal amount;
    private BigDecimal sharedAmount;
    private BigDecimal ownAmount;
    private CostExportTargetStatus status;
}
