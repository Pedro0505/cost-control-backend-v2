package pedro.cost.control.domain.cost.assemblers;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.domain.cashflow.services.FinancialBalanceService;
import pedro.cost.control.domain.cost.dtos.CostOutputDTO;
import pedro.cost.control.domain.cost.dtos.CostSummaryOutputDTO;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.mappers.CostMapper;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.services.CostShareService;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CostSummaryAssembler {

    private final FinancialBalanceService financialBalanceService;
    private final CostRepository costRepository;
    private final CostMapper costMapper;
    private final CostShareService costShareService;

    public CostSummaryOutputDTO assemble(Cost cost, Long userId) {
        Integer year = cost.getMonthlyBalance().getReferenceYear();
        Integer month = cost.getMonthlyBalance().getReferenceMonth();

        CostSummaryOutputDTO dto = costMapper.costToCostSummaryOutputDTO(cost);
        BigDecimal sharedAmount = CostShareService.sharedAmount(cost);
        dto.setSharedAmount(sharedAmount);
        dto.setOwnAmount(cost.getAmount().subtract(sharedAmount));
        dto.setShares(costShareService.toOutput(cost));

        List<CostOutputDTO> costs = costShareService.enrich(costRepository.findAllCostByYearMonth(year, month, userId));
        dto.setMoneySummary(financialBalanceService.calculateMoneySummaryAllowingNoIncome(costs, year, month, userId));

        return dto;
    }
}
