package pedro.cost.control.domain.cost.share.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/** Quanto uma pessoa deve ao usuário em um mês, com o detalhe de cada custo. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class PersonReceivableOutputDTO {
    private Long personId;
    private String personName;
    /** Soma de todas as partes da pessoa no mês. */
    private BigDecimal total;
    /** Quanto ela já devolveu. */
    private BigDecimal reimbursed;
    /** Quanto ainda falta ela devolver. */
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
