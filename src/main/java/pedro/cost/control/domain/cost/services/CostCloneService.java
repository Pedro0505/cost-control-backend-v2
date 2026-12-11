package pedro.cost.control.domain.cost.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pedro.cost.control.common.MonetaryCalculationRules;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.share.services.CostShareService;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Regras compartilhadas para copiar um custo de um mês para outro (importação de recorrentes e exportação de
 * um custo específico): recalcula custos percentuais sobre a renda do mês de destino, zera o status de pago e
 * copia as divisões com outras pessoas como não reembolsadas.
 */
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
                .user(source.getUser())
                .build();

        costShareService.copyShares(source, clone);

        return clone;
    }

    public BigDecimal calculateAmount(Cost cost, BigDecimal targetIncome) {
        if (!CostCalculationType.PERCENTAGE.equals(cost.getCalculationType())) {
            return cost.getAmount();
        }

        return MonetaryCalculationRules.applyPercentage(targetIncome, cost.getPercentage());
    }

    /** Chave usada para considerar que um custo já existe no mês de destino. */
    public static String duplicityKey(Cost cost) {
        return cost.getCalculationType() + "|" + normalizeDescription(cost.getDescription());
    }

    public static String normalizeDescription(String description) {
        return description.trim().toLowerCase(Locale.ROOT);
    }
}
