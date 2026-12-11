package pedro.cost.control.domain.cost.share.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CostShareOutputDTO {
    private Long id;
    private Long costId;
    private Long personId;
    private String personName;
    private BigDecimal amount;
    private Boolean reimbursed;
}
