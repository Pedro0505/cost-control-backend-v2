package pedro.cost.control.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MonetaryCalculationRules {
    private MonetaryCalculationRules() {}

    public static final int MONEY_SCALE = 2;
    public static final RoundingMode MONEY_ROUNDING = RoundingMode.HALF_EVEN;

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    public static BigDecimal applyPercentage(BigDecimal baseAmount, BigDecimal percentage) {
        return baseAmount.multiply(percentage).divide(ONE_HUNDRED, MONEY_SCALE, MONEY_ROUNDING);
    }
}
