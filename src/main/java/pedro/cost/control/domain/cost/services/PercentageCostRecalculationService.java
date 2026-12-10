package pedro.cost.control.domain.cost.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.common.MonetaryCalculationRules;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.income.repositories.IncomeRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PercentageCostRecalculationService {

    private final CostRepository costRepository;
    private final IncomeRepository incomeRepository;

    public void recalculate(Integer year, Integer month, Long userId) {
        List<Cost> percentageCosts = costRepository.findAllPercentageCostByYearMonth(year, month, userId);

        if (percentageCosts.isEmpty()) {
            return;
        }

        BigDecimal totalIncome = incomeRepository.sumAmountByMonth(year, month, userId).orElse(BigDecimal.ZERO);

        percentageCosts.forEach(cost ->
                cost.setAmount(MonetaryCalculationRules.applyPercentage(totalIncome, cost.getPercentage()))
        );

        costRepository.saveAll(percentageCosts);
    }
}
