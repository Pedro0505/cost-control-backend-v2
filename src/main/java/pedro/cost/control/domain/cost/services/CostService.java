package pedro.cost.control.domain.cost.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.NotFoundException;
import pedro.cost.control.config.exceptions.ResourceNotFoundException;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.cost.assemblers.CostSummaryAssembler;
import pedro.cost.control.domain.cost.contexts.CostCreationContext;
import pedro.cost.control.domain.cost.dtos.CostOutputDTO;
import pedro.cost.control.domain.cost.dtos.CostSummaryOutputDTO;
import pedro.cost.control.domain.cost.dtos.CreateCostInputDTO;
import pedro.cost.control.domain.cost.dtos.ImportCostRecurrentInputDTO;
import pedro.cost.control.domain.cost.dtos.PreviewRecurrentCostsForImportOutPutDTO;
import pedro.cost.control.domain.cost.dtos.UpdateCostInputDTO;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.entities.CostDescription;
import pedro.cost.control.domain.cost.factories.CostCreationContextFactory;
import pedro.cost.control.domain.cost.factories.CostFactory;
import pedro.cost.control.domain.cost.factories.CostUpdateAmountFactory;
import pedro.cost.control.domain.cost.mappers.CostMapper;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.services.CostShareService;
import pedro.cost.control.security.CustomUserDetails;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CostService {
    private final CostRepository costRepository;
    private final CostCreationContextFactory costCreationContextFactory;
    private final CostSummaryAssembler costSummaryAssembler;
    private final RecurrentCostImporterService importRecurrentCosts;
    private final CostFactory costFactory;
    private final CostUpdateAmountFactory costUpdateAmountFactory;
    private final CostMapper costMapper;
    private final CostDescriptionService costDescriptionService;
    private final CostShareService costShareService;

    @Transactional
    public CostSummaryOutputDTO create(CreateCostInputDTO dto, CustomUserDetails user) {
        CostCreationContext context = costCreationContextFactory.create(dto, user.getId());
        CostDescription costDescription = costDescriptionService.resolve(dto.getCostDescriptionId(), dto.getDescription(), user.getUser());
        if (Boolean.TRUE.equals(dto.getApplyCategory())) {
            costDescriptionService.applyCategory(costDescription, dto.getCostCategoryId(), dto.getCategoryName(), user.getUser());
        }
        Cost cost = costFactory.create(context, costDescription, user.getUser());
        costShareService.replaceShares(cost, dto.getShares(), user.getUser());
        Cost saved = costRepository.save(cost);

        return costSummaryAssembler.assemble(saved, user.getId());
    }

    @Transactional
    public CostSummaryOutputDTO delete(Long id, Long userId) {
        Cost cost = findCostByIdAndUserId(id, userId);

        int deletedRows = costRepository.deleteCostByIdAndUserId(cost.getId(), userId);

        if (deletedRows == 0) {
            throw new NotFoundException("Custo não encontrado");
        }

        return costSummaryAssembler.assemble(cost, userId);
    }

    @Transactional
    public CostSummaryOutputDTO update(Long id, UpdateCostInputDTO updateCostInputDTO, Long userId) {
        Cost cost = findCostByIdAndUserId(id, userId);
        BigDecimal updateAmount = costUpdateAmountFactory.getUpdateAmount(cost, updateCostInputDTO, userId);

        CostDescription costDescription = costDescriptionService.resolve(
                updateCostInputDTO.getCostDescriptionId(), updateCostInputDTO.getDescription(), cost.getUser()
        );
        if (Boolean.TRUE.equals(updateCostInputDTO.getApplyCategory())) {
            costDescriptionService.applyCategory(
                    costDescription, updateCostInputDTO.getCostCategoryId(), updateCostInputDTO.getCategoryName(), cost.getUser()
            );
        }

        boolean amountDropped = updateAmount.compareTo(cost.getAmount()) < 0;
        cost.setAmount(updateAmount);
        cost.setPercentage(updateCostInputDTO.getPercentage());
        cost.setCostDescription(costDescription);
        cost.setDescription(costDescription.getName());
        cost.setPaid(updateCostInputDTO.getPaid());
        cost.setPaymentDate(updateCostInputDTO.getPaymentDate());
        cost.setRecurrent(updateCostInputDTO.getRecurrent());
        cost.setCalculationType(updateCostInputDTO.getCalculationType());

        if (updateCostInputDTO.getShares() != null) {
            costShareService.replaceShares(cost, updateCostInputDTO.getShares(), cost.getUser());
        } else if (amountDropped) {
            costShareService.validateTotal(cost);
        }

        costRepository.save(cost);

        return costSummaryAssembler.assemble(cost, userId);
    }

    public Cost findCostByIdAndUserId(Long id, Long userId) {
        return costRepository.findCostByIdAndUserId(id, userId).orElseThrow(() -> new ResourceNotFoundException("Custo não encontrado"));
    }

    public List<CostOutputDTO> getAllCostByYearMonth(Integer year, Integer month, Long userId) {
        return costShareService.enrich(costRepository.findAllCostByYearMonth(year, month, userId));
    }

    public List<CostOutputDTO> getAllCostByPaymentYearMonth(Integer year, Integer month, Long userId) {
        YearMonth yearMonth = YearMonth.of(year, month);
        return costShareService.enrich(costRepository.findAllCostByPaymentYearMonth(
                year, month, yearMonth.atDay(1), yearMonth.atEndOfMonth(), userId
        ));
    }

    @Transactional
    public void importRecurrentCosts(ImportCostRecurrentInputDTO dto, Long userId) {
        MonthlyBalance targetBalance = costCreationContextFactory.getMonthlyBalanceByYearAndMonth(
                dto.getTargetReferenceYear(), dto.getTargetReferenceMonth(), userId
        );

        importRecurrentCosts.importRecurrentCosts(dto, targetBalance, userId);
    }

    public List<PreviewRecurrentCostsForImportOutPutDTO> getPreviewRecurrentCostsForImport(
            Integer sourceReferenceYear,
            Integer sourceReferenceMonth,
            Integer targetReferenceYear,
            Integer targetReferenceMonth,
            Long userId
    ) {
        MonthlyBalance targetBalance = costCreationContextFactory.getMonthlyBalanceByYearAndMonth(
                targetReferenceYear, targetReferenceMonth, userId
        );

        List<Cost> recalculatedCostFromTarget = importRecurrentCosts.getRecalculatedCostFromTarget(
                sourceReferenceYear,
                sourceReferenceMonth,
                targetReferenceYear,
                targetReferenceMonth,
                targetBalance,
                userId
        );

        List<Cost> recalculatedCostFromTargetRecurrent = recalculatedCostFromTarget.stream()
                .filter(Cost::getRecurrent)
                .toList();

        return costMapper.costToPreviewRecurrentCostsForImportOutPutDTO(recalculatedCostFromTargetRecurrent);
    }
}
