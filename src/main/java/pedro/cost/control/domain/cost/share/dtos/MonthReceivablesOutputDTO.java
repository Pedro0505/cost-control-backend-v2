package pedro.cost.control.domain.cost.share.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class MonthReceivablesOutputDTO {
    private Integer year;
    private Integer month;
    private BigDecimal totalPaid;
    private BigDecimal ownAmount;
    private BigDecimal totalShared;
    private BigDecimal totalReimbursed;
    private BigDecimal totalPending;
    private List<PersonReceivableOutputDTO> people;
}
