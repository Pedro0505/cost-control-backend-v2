package pedro.cost.control.domain.cost.services;

import pedro.cost.control.domain.cost.share.services.CostShareService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.cost.dtos.ImportCostRecurrentInputDTO;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.income.services.IncomeService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecurrentCostImporterService {

    private final CostRepository costRepository;
    private final IncomeService incomeService;
    private final CostCloneService costCloneService;

    public void importRecurrentCosts(ImportCostRecurrentInputDTO input, MonthlyBalance targetMonthlyBalance, Long userId) {
        List<Cost> costsToPersist = getRecalculatedCostFromTarget(
                input.getSourceReferenceYear(),
                input.getSourceReferenceMonth(),
                input.getTargetReferenceYear(),
                input.getTargetReferenceMonth(),
                targetMonthlyBalance,
                userId
        );

        costRepository.saveAll(costsToPersist.stream().filter(cost -> !CostShareService.sharesExceedAmount(cost)).toList());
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
                .map(CostCloneService::duplicityKey)
                .collect(Collectors.toSet());

        return sourceCosts.stream()
                .filter(cost -> !existingInTarget.contains(CostCloneService.duplicityKey(cost)))
                .map(cost -> costCloneService.cloneToTarget(cost, targetMonthlyBalance, targetIncome))
                .toList();
    }
}
