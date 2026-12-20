package pedro.cost.control.domain.cost.dtos;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.share.dtos.CostShareOutputDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@NoArgsConstructor
@Getter
@Setter
public class CostOutputDTO {
    private Long id;
    private CostCalculationType calculationType;
    private BigDecimal amount;
    private BigDecimal percentage;
    private String description;
    private Long costDescriptionId;
    private Long costCategoryId;
    private String costCategoryName;
    private Boolean recurrent;
    private Boolean paid;
    private LocalDate paymentDate;
    private Integer referenceYear;
    private Integer referenceMonth;
    private BigDecimal sharedAmount = BigDecimal.ZERO;
    private BigDecimal ownAmount;
    private BigDecimal pendingReimbursement = BigDecimal.ZERO;
    private List<CostShareOutputDTO> shares = new ArrayList<>();

    public CostOutputDTO(Long id, CostCalculationType calculationType, BigDecimal amount, BigDecimal percentage, String description, Long costDescriptionId, Long costCategoryId, String costCategoryName, Boolean recurrent, Boolean paid, LocalDate paymentDate, Integer referenceYear, Integer referenceMonth) {
        this.id = id;
        this.calculationType = calculationType;
        this.amount = amount;
        this.description = description;
        this.costDescriptionId = costDescriptionId;
        this.costCategoryId = costCategoryId;
        this.costCategoryName = costCategoryName;
        this.recurrent = recurrent;
        this.paid = paid;
        this.paymentDate = paymentDate;
        this.referenceYear = referenceYear;
        this.referenceMonth = referenceMonth;
        this.percentage = percentage;
        this.ownAmount = amount;
    }

    public void applyShares(List<CostShareOutputDTO> costShares) {
        this.shares = new ArrayList<>(costShares);
        this.sharedAmount = costShares.stream()
                .map(CostShareOutputDTO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        this.pendingReimbursement = costShares.stream()
                .filter(share -> !Boolean.TRUE.equals(share.getReimbursed()))
                .map(CostShareOutputDTO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        this.ownAmount = amount.subtract(sharedAmount);
    }
}
