package pedro.cost.control.domain.cost.analytics.dtos;

public enum CategoryVariationStatus {
    /** Só existe no mês atual. */
    NEW,
    /** Só existia no mês base. */
    REMOVED,
    INCREASED,
    DECREASED,
    UNCHANGED
}
