package pedro.cost.control.domain.cost.dtos;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.share.dtos.CostShareOutputDTO;

import java.math.BigDecimal;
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
    /** Soma das partes de outras pessoas neste custo. */
    private BigDecimal sharedAmount = BigDecimal.ZERO;
    /** Parte que é realmente do usuário ({@code amount - sharedAmount}). */
    private BigDecimal ownAmount;
    /** Quanto das partes de outras pessoas ainda não foi devolvido. */
    private BigDecimal pendingReimbursement = BigDecimal.ZERO;
    private List<CostShareOutputDTO> shares = new ArrayList<>();

    public CostOutputDTO(Long id, CostCalculationType calculationType, BigDecimal amount, BigDecimal percentage, String description, Long costDescriptionId, Long costCategoryId, String costCategoryName, Boolean recurrent, Boolean paid) {
        this.id = id;
        this.calculationType = calculationType;
        this.amount = amount;
        this.description = description;
        this.costDescriptionId = costDescriptionId;
        this.costCategoryId = costCategoryId;
        this.costCategoryName = costCategoryName;
        this.recurrent = recurrent;
        this.paid = paid;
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
