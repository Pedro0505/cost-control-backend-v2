package pedro.cost.control.domain.cost.export.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pedro.cost.control.domain.cost.enums.CostCalculationType;

import java.math.BigDecimal;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class CostExportPreviewOutputDTO {
    private Long sourceCostId;
    private Integer sourceReferenceYear;
    private Integer sourceReferenceMonth;
    private String description;
    private Long costDescriptionId;
    private CostCalculationType calculationType;
    private BigDecimal percentage;
    private BigDecimal sourceAmount;
    private Boolean recurrent;
    private BigDecimal sharedAmount;
    private List<CostExportPreviewTargetOutputDTO> targets;
}
