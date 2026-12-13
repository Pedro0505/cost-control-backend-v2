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
public class PersonReceivableOutputDTO {
    private Long personId;
    private String personName;
    private BigDecimal total;
    private BigDecimal reimbursed;
    private BigDecimal pending;
    private List<PersonReceivableItemDTO> items;

    @AllArgsConstructor
    @NoArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class PersonReceivableItemDTO {
        private Long shareId;
        private Long costId;
        private String costDescription;
        private BigDecimal costAmount;
        private BigDecimal amount;
        private Boolean reimbursed;
    }
}
