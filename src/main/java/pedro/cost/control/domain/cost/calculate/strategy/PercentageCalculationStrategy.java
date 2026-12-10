package pedro.cost.control.domain.cost.calculate.strategy;

import org.springframework.stereotype.Component;
import pedro.cost.control.common.MonetaryCalculationRules;
import pedro.cost.control.domain.cost.calculate.context.CostCalculationContext;
import pedro.cost.control.domain.cost.enums.CostCalculationType;

import java.math.BigDecimal;

@Component
public class PercentageCalculationStrategy implements CostCalculationStrategy {
    @Override
    public CostCalculationType getType() {
        return CostCalculationType.PERCENTAGE;
    }

    @Override
    public BigDecimal calculate(CostCalculationContext context) {
        return MonetaryCalculationRules.applyPercentage(context.getPercentageAmount(), context.getPercentage());
    }
}
