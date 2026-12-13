package pedro.cost.control.domain.cost.resolvers;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.domain.cost.calculate.services.CostCalculationService;
import pedro.cost.control.domain.cost.contexts.AmountCalculationContext;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class CostAmountResolver {
    private final CostCalculationService costCalculationService;

    public BigDecimal resolve(AmountCalculationContext amountCalculationContext, Long userId) {
        return costCalculationService.calculateAmount(amountCalculationContext, userId);
    }

    public BigDecimal resolveAllowingNoIncome(AmountCalculationContext amountCalculationContext, Long userId) {
        return costCalculationService.calculateAmountAllowingNoIncome(amountCalculationContext, userId);
    }
}
