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
    private CostExportTargetStatus status;
    private Long costId;
    private BigDecimal amount;
}
