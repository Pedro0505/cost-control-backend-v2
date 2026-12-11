package pedro.cost.control.domain.cost.export.enums;

/** Situação de um mês de destino na exportação de um custo. */
public enum CostExportTargetStatus {
    /** Preview: o custo pode ser exportado para o mês. */
    AVAILABLE,
    /** Exportação: o custo foi criado no mês. */
    CREATED,
    /** Já existe no mês um custo com o mesmo tipo de cálculo e a mesma descrição; o mês é ignorado. */
    DUPLICATE,
    /** O valor recalculado no mês ficaria menor que a soma das partes de outras pessoas; o mês é ignorado. */
    SHARES_EXCEED_AMOUNT
}
