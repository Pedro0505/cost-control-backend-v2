package pedro.cost.control.domain.cost.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pedro.cost.control.common.MonetaryCalculationRules;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.share.services.CostShareService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class CostCloneService {

    private final CostShareService costShareService;

    public Cost cloneToTarget(Cost source, MonthlyBalance targetBalance, BigDecimal targetIncome) {
        Cost clone = Cost.builder()
                .amount(calculateAmount(source, targetIncome))
                .percentage(source.getPercentage())
                .calculationType(source.getCalculationType())
                .description(source.getDescription())
                .costDescription(source.getCostDescription())
                .recurrent(source.getRecurrent())
                .monthlyBalance(targetBalance)
                .paid(false)
                .paymentDate(shiftPaymentDate(source, targetBalance))
                .user(source.getUser())
                .build();

        costShareService.copyShares(source, clone);

        return clone;
    }

    public static LocalDate shiftPaymentDate(Cost source, MonthlyBalance targetBalance) {
        if (source.getPaymentDate() == null) {
            return null;
        }
        MonthlyBalance sourceBalance = source.getMonthlyBalance();
        long months = ChronoUnit.MONTHS.between(
                YearMonth.of(sourceBalance.getReferenceYear(), sourceBalance.getReferenceMonth()),
                YearMonth.of(targetBalance.getReferenceYear(), targetBalance.getReferenceMonth())
        );
        return source.getPaymentDate().plusMonths(months);
    }

    public BigDecimal calculateAmount(Cost cost, BigDecimal targetIncome) {
        if (!CostCalculationType.PERCENTAGE.equals(cost.getCalculationType())) {
            return cost.getAmount();
        }

        return MonetaryCalculationRules.applyPercentage(targetIncome, cost.getPercentage());
    }

    public static String duplicityKey(Cost cost) {
        return cost.getCalculationType() + "|" + normalizeDescription(cost.getDescription());
    }

    public static String normalizeDescription(String description) {
        return description.trim().toLowerCase(Locale.ROOT);
    }
}
