package pedro.cost.control.domain.cost.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.common.MonetaryCalculationRules;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.cost.dtos.ImportCostRecurrentInputDTO;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.income.services.IncomeService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecurrentCostImporterService {

    private final CostRepository costRepository;
    private final IncomeService incomeService;

    public void importRecurrentCosts(ImportCostRecurrentInputDTO input, MonthlyBalance targetMonthlyBalance, Long userId) {
        List<Cost> costsToPersist = getRecalculatedCostFromTarget(
                input.getSourceReferenceYear(),
                input.getSourceReferenceMonth(),
                input.getTargetReferenceYear(),
                input.getTargetReferenceMonth(),
                targetMonthlyBalance,
                userId
        );

        costRepository.saveAll(costsToPersist);
    }

    public List<Cost> getRecalculatedCostFromTarget(
            Integer sourceReferenceYear,
            Integer sourceReferenceMonth,
            Integer targetReferenceYear,
            Integer targetReferenceMonth,
            MonthlyBalance targetMonthlyBalance,
            Long userId
    ) {
        if (sourceReferenceYear.equals(targetReferenceYear) && sourceReferenceMonth.equals(targetReferenceMonth)) {
            throw new BadRequestException("O mês de origem e o mês de destino devem ser diferentes");
        }

        List<Cost> sourceCosts = costRepository.findAllRecurrentCostByYearMonth(sourceReferenceYear, sourceReferenceMonth, userId);
        BigDecimal targetIncome = incomeService.getTotalIncomeByYearAndMonth(targetReferenceYear, targetReferenceMonth, userId);

        Set<String> existingInTarget = costRepository.findAllCostEntitiesByYearMonth(targetReferenceYear, targetReferenceMonth, userId)
                .stream()
                .map(RecurrentCostImporterService::duplicityKey)
                .collect(Collectors.toSet());

        return sourceCosts.stream()
                .filter(cost -> !existingInTarget.contains(duplicityKey(cost)))
                .map(cost -> cloneAndRecalculate(cost, targetMonthlyBalance, targetIncome))
                .toList();
    }

    private static String duplicityKey(Cost cost) {
        return cost.getCalculationType() + "|" + cost.getDescription().trim().toLowerCase(Locale.ROOT);
    }

    private Cost cloneAndRecalculate(Cost source, MonthlyBalance targetBalance, BigDecimal targetIncome) {
        return Cost.builder()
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
    }

    private BigDecimal calculateAmount(Cost cost, BigDecimal targetIncome) {
        if (!CostCalculationType.PERCENTAGE.equals(cost.getCalculationType())) {
            return cost.getAmount();
        }

        return MonetaryCalculationRules.applyPercentage(targetIncome, cost.getPercentage());
    }
}
