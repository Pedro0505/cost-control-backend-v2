package pedro.cost.control.domain.cost.share.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/** Visão do mês: quanto o usuário pagou, quanto é dele e quanto as outras pessoas devem devolver. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class MonthReceivablesOutputDTO {
    private Integer year;
    private Integer month;
    /** Total pago pelo usuário (soma de todos os custos). */
    private BigDecimal totalPaid;
    /** Parte que é realmente do usuário (totalPaid - totalShared). */
    private BigDecimal ownAmount;
    /** Total que as outras pessoas devem devolver. */
    private BigDecimal totalShared;
    private BigDecimal totalReimbursed;
    private BigDecimal totalPending;
    private List<PersonReceivableOutputDTO> people;
}
