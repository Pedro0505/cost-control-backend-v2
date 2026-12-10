package pedro.cost.control.domain.income.factories;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.balance.services.MonthlyBalanceService;
import pedro.cost.control.domain.calendar.services.BusinessDayService;
import pedro.cost.control.domain.contract.dtos.ContractSummaryDTO;
import pedro.cost.control.domain.contract.enums.ContractType;
import pedro.cost.control.domain.contract.services.EmploymentContractService;
import pedro.cost.control.domain.income.contexts.IncomeCreationContext;
import pedro.cost.control.domain.income.dtos.IncomeInputCreateDTO;
import pedro.cost.control.domain.income.resolvers.IncomeAmountResolver;
import pedro.cost.control.domain.user.entities.User;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class IncomeCreationContextFactory {
    private final EmploymentContractService employmentContractService;
    private final MonthlyBalanceService monthlyBalanceService;
    private final IncomeAmountResolver incomeAmountResolver;
    private final BusinessDayService businessDayService;

    public IncomeCreationContext create(IncomeInputCreateDTO dto, User user) {
        ContractSummaryDTO contract = employmentContractService.getOpenedEmploymentContract(dto.getReferenceDate(), user.getId());

        checkIncomeCreateCorrespondsTheCurrentContract(dto.getContractType(), contract);
        fillPjBusinessDaysIfMissing(dto, contract);

        MonthlyBalance balance = monthlyBalanceService.getOrCreateMonthlyBalance(
                dto.getReferenceDate().getYear(),
                dto.getReferenceDate().getMonthValue(),
                user
        );

        BigDecimal amount = incomeAmountResolver.resolve(dto, contract);

        return IncomeCreationContext.builder()
                .input(dto)
                .contractSummary(contract)
                .monthlyBalance(balance)
                .amount(amount)
                .build();
    }

    /** Sem dias úteis informados, usa os dias úteis do mês anterior (calendário de São Paulo). */
    private void fillPjBusinessDaysIfMissing(IncomeInputCreateDTO dto, ContractSummaryDTO currentContract) {
        boolean isPj = ContractType.PJ.name().equals(currentContract.getContractType());
        Integer businessDays = dto.getBusinessDays();
        if (isPj && (businessDays == null || businessDays <= 0)) {
            dto.setBusinessDays(businessDayService.businessDaysWorkedBefore(dto.getReferenceDate()));
        }
    }

    private void checkIncomeCreateCorrespondsTheCurrentContract(ContractType contractTypeToCreate, ContractSummaryDTO currentContract) {
        if (!currentContract.getContractType().equals(contractTypeToCreate.name())) {
            throw new BadRequestException("O contrato ativo para essa data é " + currentContract.getContractType());
        }
    }
}
