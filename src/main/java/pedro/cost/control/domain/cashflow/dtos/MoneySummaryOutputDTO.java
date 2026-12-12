package pedro.cost.control.domain.cashflow.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class MoneySummaryOutputDTO {
    private BigDecimal income;
    private BigDecimal expense;
    private BigDecimal paidExpense;
    private BigDecimal unpaidExpense;
    private BigDecimal balance;
    /** Parte das despesas que é realmente do usuário (expense - receivable). */
    private BigDecimal ownExpense;
    /** Total que outras pessoas devem devolver ao usuário no mês. */
    private BigDecimal receivable;
    /** Quanto do {@code receivable} ainda não foi devolvido. */
    private BigDecimal receivablePending;
    /** Saldo considerando que todas as pessoas devolvam suas partes (income - ownExpense). */
    private BigDecimal projectedBalance;
}
