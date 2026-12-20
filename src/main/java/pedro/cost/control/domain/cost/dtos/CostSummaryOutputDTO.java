package pedro.cost.control.domain.cost.dtos;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pedro.cost.control.domain.cashflow.dtos.MoneySummaryOutputDTO;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.share.dtos.CostShareOutputDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@NoArgsConstructor
@Getter
@Setter
public class CostSummaryOutputDTO {
    private Long id;
    private CostCalculationType calculationType;
    private BigDecimal amount;
    private String description;
    private Long costDescriptionId;
    private Long costCategoryId;
    private String costCategoryName;
    private Boolean recurrent;
    private Boolean paid;
    private LocalDate paymentDate;
    private MoneySummaryOutputDTO moneySummary;
    private BigDecimal percentage;
    private BigDecimal sharedAmount;
    private BigDecimal ownAmount;
    private List<CostShareOutputDTO> shares;
}
