package pedro.cost.control.domain.cost.export.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.balance.services.MonthlyBalanceService;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.export.dtos.CostExportPreviewOutputDTO;
import pedro.cost.control.domain.cost.export.dtos.CostExportPreviewTargetOutputDTO;
import pedro.cost.control.domain.cost.export.dtos.CostExportResultOutputDTO;
import pedro.cost.control.domain.cost.export.dtos.CostExportResultTargetOutputDTO;
import pedro.cost.control.domain.cost.export.dtos.ExportCostInputDTO;
import pedro.cost.control.domain.cost.export.dtos.ExportCostTargetInputDTO;
import pedro.cost.control.domain.cost.export.enums.CostExportTargetStatus;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.services.CostCloneService;
import pedro.cost.control.domain.cost.services.CostService;
import pedro.cost.control.domain.cost.share.services.CostShareService;
import pedro.cost.control.domain.income.services.IncomeService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Exporta um custo específico para N meses que já existem e têm renda atribuída, com as mesmas regras da
 * importação de recorrentes: custos percentuais são recalculados sobre a renda do destino, o custo nasce não pago,
 * as divisões com outras pessoas são copiadas como não reembolsadas e meses que já têm um custo equivalente
 * (mesmo tipo de cálculo e mesma descrição) são ignorados.
 */
@Service
@RequiredArgsConstructor
public class CostExportService {

    private final CostService costService;
    private final CostRepository costRepository;
    private final CostCloneService costCloneService;
    private final MonthlyBalanceService monthlyBalanceService;
    private final IncomeService incomeService;

    @Transactional
    public CostExportPreviewOutputDTO preview(Long costId, Long userId) {
        Cost source = costService.findCostByIdAndUserId(costId, userId);
        int sourceKey = key(source.getMonthlyBalance());
        Set<Integer> monthsWithEquivalentCost = monthsWithEquivalentCost(source, userId);
        BigDecimal sharedAmount = CostShareService.sharedAmount(source);

        List<CostExportPreviewTargetOutputDTO> targets = monthlyBalanceService.findAllWithIncomeRelation(userId).stream()
                .filter(balance -> key(balance) != sourceKey)
                .sorted(Comparator.comparingInt(CostExportService::key))
                .map(balance -> {
                    BigDecimal income = incomeOf(balance, userId);
                    BigDecimal amount = costCloneService.calculateAmount(source, income);

                    return CostExportPreviewTargetOutputDTO.builder()
                            .referenceYear(balance.getReferenceYear())
                            .referenceMonth(balance.getReferenceMonth())
                            .targetIncome(income)
                            .amount(amount)
                            .sharedAmount(sharedAmount)
                            .ownAmount(amount.subtract(sharedAmount))
                            .status(statusFor(key(balance), amount, sharedAmount, monthsWithEquivalentCost, CostExportTargetStatus.AVAILABLE))
                            .build();
                })
                .toList();

        return CostExportPreviewOutputDTO.builder()
                .sourceCostId(source.getId())
                .sourceReferenceYear(source.getMonthlyBalance().getReferenceYear())
                .sourceReferenceMonth(source.getMonthlyBalance().getReferenceMonth())
                .description(source.getDescription())
                .costDescriptionId(source.getCostDescription() == null ? null : source.getCostDescription().getId())
                .calculationType(source.getCalculationType())
                .percentage(source.getPercentage())
                .sourceAmount(source.getAmount())
                .recurrent(source.getRecurrent())
                .sharedAmount(sharedAmount)
                .targets(targets)
                .build();
    }

    @Transactional
    public CostExportResultOutputDTO export(ExportCostInputDTO input, Long userId) {
        Cost source = costService.findCostByIdAndUserId(input.getCostId(), userId);
        int sourceKey = key(source.getMonthlyBalance());

        Set<Integer> requestedKeys = new TreeSet<>();
        input.getTargets().forEach(target -> requestedKeys.add(key(target)));

        if (requestedKeys.contains(sourceKey)) {
            throw new BadRequestException("O mês de origem do custo não pode ser um mês de destino");
        }

        List<MonthlyBalance> targetBalances = resolveTargetBalances(requestedKeys, userId);
        Set<Integer> monthsWithEquivalentCost = monthsWithEquivalentCost(source, userId);
        BigDecimal sharedAmount = CostShareService.sharedAmount(source);

        List<CostExportResultTargetOutputDTO> results = new ArrayList<>();
        int created = 0;

        for (MonthlyBalance balance : targetBalances) {
            BigDecimal income = incomeOf(balance, userId);
            BigDecimal amount = costCloneService.calculateAmount(source, income);
            CostExportTargetStatus status = statusFor(key(balance), amount, sharedAmount, monthsWithEquivalentCost, CostExportTargetStatus.CREATED);
            Long createdId = null;

            if (status == CostExportTargetStatus.CREATED) {
                Cost clone = costCloneService.cloneToTarget(source, balance, income);
                createdId = costRepository.save(clone).getId();
                created++;
            }

            results.add(CostExportResultTargetOutputDTO.builder()
                    .referenceYear(balance.getReferenceYear())
                    .referenceMonth(balance.getReferenceMonth())
                    .status(status)
                    .costId(createdId)
                    .amount(amount)
                    .build());
        }

        return CostExportResultOutputDTO.builder()
                .sourceCostId(source.getId())
                .createdCount(created)
                .skippedCount(results.size() - created)
                .targets(results)
                .build();
    }

    /** Todos os meses pedidos precisam existir e ter renda; caso contrário nada é exportado. */
    private List<MonthlyBalance> resolveTargetBalances(Set<Integer> requestedKeys, Long userId) {
        List<MonthlyBalance> withIncome = monthlyBalanceService.findAllWithIncomeRelation(userId);
        Set<Integer> availableKeys = new HashSet<>();
        withIncome.forEach(balance -> availableKeys.add(key(balance)));

        List<String> unavailable = requestedKeys.stream()
                .filter(requested -> !availableKeys.contains(requested))
                .map(requested -> String.format("%02d/%d", requested % 100, requested / 100))
                .toList();

        if (!unavailable.isEmpty()) {
            throw new BadRequestException("Os meses " + String.join(", ", unavailable) + " não existem ou não têm renda atribuída");
        }

        return withIncome.stream()
                .filter(balance -> requestedKeys.contains(key(balance)))
                .sorted(Comparator.comparingInt(CostExportService::key))
                .toList();
    }

    private Set<Integer> monthsWithEquivalentCost(Cost source, Long userId) {
        return new HashSet<>(costRepository.findYearMonthKeysWithEquivalentCost(
                source.getCalculationType(),
                CostCloneService.normalizeDescription(source.getDescription()),
                userId
        ));
    }

    private static CostExportTargetStatus statusFor(
            int targetKey,
            BigDecimal amount,
            BigDecimal sharedAmount,
            Set<Integer> monthsWithEquivalentCost,
            CostExportTargetStatus okStatus
    ) {
        if (monthsWithEquivalentCost.contains(targetKey)) {
            return CostExportTargetStatus.DUPLICATE;
        }

        if (sharedAmount.compareTo(amount) > 0) {
            return CostExportTargetStatus.SHARES_EXCEED_AMOUNT;
        }

        return okStatus;
    }

    private BigDecimal incomeOf(MonthlyBalance balance, Long userId) {
        return incomeService.findTotalIncomeByYearAndMonth(balance.getReferenceYear(), balance.getReferenceMonth(), userId)
                .orElse(BigDecimal.ZERO);
    }

    private static int key(MonthlyBalance balance) {
        return balance.getReferenceYear() * 100 + balance.getReferenceMonth();
    }

    private static int key(ExportCostTargetInputDTO target) {
        return target.getReferenceYear() * 100 + target.getReferenceMonth();
    }
}
