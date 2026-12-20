package pedro.cost.control.domain.sync.services;

import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.EmploymentContractClt;
import pedro.cost.control.domain.contract.entities.EmploymentContractPj;
import pedro.cost.control.domain.contract.entities.PjMonthlyWork;
import pedro.cost.control.domain.contract.repositories.EmploymentContractRepository;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.cost.category.entities.CostCategory;
import pedro.cost.control.domain.cost.category.repositories.CostCategoryRepository;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.entities.CostDescription;
import pedro.cost.control.domain.cost.repositories.CostDescriptionRepository;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.dtos.CostSharePersonOutputDTO;
import pedro.cost.control.domain.cost.share.repositories.CostSharePersonRepository;
import pedro.cost.control.domain.income.entities.Income;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.domain.sync.dtos.SyncCategoryDTO;
import pedro.cost.control.domain.sync.dtos.SyncContractDTO;
import pedro.cost.control.domain.sync.dtos.SyncCostDTO;
import pedro.cost.control.domain.sync.dtos.SyncCostShareDTO;
import pedro.cost.control.domain.sync.dtos.SyncDeletedContractDTO;
import pedro.cost.control.domain.sync.dtos.SyncIncomeDTO;
import pedro.cost.control.domain.sync.dtos.SyncMonthDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;
import pedro.cost.control.domain.sync.dtos.SyncPjWorkDTO;

import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class SyncExportService {

    private final EmploymentContractRepository employmentContractRepository;
    private final PjMonthlyWorkRepository pjMonthlyWorkRepository;
    private final IncomeRepository incomeRepository;
    private final CostRepository costRepository;
    private final CostSharePersonRepository costSharePersonRepository;
    private final CostCategoryRepository costCategoryRepository;
    private final CostDescriptionRepository costDescriptionRepository;
    private final SyncDeletedContractService syncDeletedContractService;

    @Transactional(readOnly = true)
    public SyncPackageDTO export(Long userId) {
        List<EmploymentContract> contracts = employmentContractRepository.findAllActiveByUserId(userId);
        Map<Long, String> keys = SyncKeys.contractKeys(contracts);
        Map<YearMonth, MonthData> months = new TreeMap<>();

        for (Income income : incomeRepository.findAllVisibleByUserId(userId)) {
            month(months, income.getMonthlyBalance()).incomes.add(new SyncIncomeDTO(
                    income.getDescription(),
                    SyncKeys.money(income.getAmount()),
                    income.getReferenceDate(),
                    income.getEmploymentContract() == null ? null : keys.get(income.getEmploymentContract().getId()),
                    income.getManualAmount()
            ));
        }

        for (Cost cost : costRepository.findAllVisibleByUserId(userId)) {
            List<SyncCostShareDTO> shares = cost.getShares().stream()
                    .map(share -> new SyncCostShareDTO(share.getPerson().getName(), SyncKeys.money(share.getAmount()), Boolean.TRUE.equals(share.getReimbursed())))
                    .sorted(Comparator.comparing(SyncCostShareDTO::person, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            CostDescription costDescription = cost.getCostDescription();
            CostCategory category = costDescription == null ? null : costDescription.getCostCategory();
            month(months, cost.getMonthlyBalance()).costs.add(new SyncCostDTO(
                    cost.getDescription(),
                    category == null ? null : category.getName(),
                    SyncKeys.money(cost.getAmount()),
                    SyncKeys.money(cost.getPercentage()),
                    cost.getCalculationType(),
                    Boolean.TRUE.equals(cost.getPaid()),
                    Boolean.TRUE.equals(cost.getRecurrent()),
                    shares,
                    cost.getPaymentDate()
            ));
        }

        for (PjMonthlyWork work : pjMonthlyWorkRepository.findAllActiveByUserId(userId)) {
            String key = keys.get(work.getEmploymentContract().getId());
            if (key == null) continue;
            months.computeIfAbsent(YearMonth.of(work.getReferenceYear(), work.getReferenceMonth()), ym -> new MonthData())
                    .pjWorks.add(new SyncPjWorkDTO(key, work.getBusinessDays()));
        }

        List<SyncContractDTO> contractDTOs = contracts.stream()
                .sorted(Comparator.comparing(EmploymentContract::getInitDate).thenComparing(EmploymentContract::getId))
                .map(contract -> toContractDTO(contract, keys.get(contract.getId())))
                .toList();

        List<String> people = costSharePersonRepository.findAllWithUsageByUserId(userId, null).stream()
                .map(CostSharePersonOutputDTO::getName)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        Map<Long, List<String>> descriptionsByCategory = new TreeMap<>();
        for (CostDescription description : costDescriptionRepository.findAllByUserId(userId)) {
            if (description.getCostCategory() == null) continue;
            descriptionsByCategory.computeIfAbsent(description.getCostCategory().getId(), id -> new ArrayList<>()).add(description.getName());
        }
        List<SyncCategoryDTO> categories = costCategoryRepository.findAllByUserId(userId).stream()
                .sorted(Comparator.comparing(CostCategory::getName, String.CASE_INSENSITIVE_ORDER))
                .map(category -> new SyncCategoryDTO(
                        category.getName(),
                        descriptionsByCategory.getOrDefault(category.getId(), List.of()).stream()
                                .sorted(String.CASE_INSENSITIVE_ORDER)
                                .toList()))
                .toList();

        List<SyncMonthDTO> monthDTOs = months.entrySet().stream()
                .map(entry -> new SyncMonthDTO(
                        entry.getKey().getYear(),
                        entry.getKey().getMonthValue(),
                        entry.getValue().incomes.stream().sorted(Comparator.comparing(SyncIncomeDTO::referenceDate).thenComparing(SyncIncomeDTO::description)).toList(),
                        entry.getValue().costs.stream().sorted(Comparator.comparing(SyncCostDTO::description, String.CASE_INSENSITIVE_ORDER)).toList(),
                        entry.getValue().pjWorks
                ))
                .toList();

        List<SyncDeletedContractDTO> deletedContracts = syncDeletedContractService.list(userId).stream()
                .filter(deleted -> !keys.containsValue(deleted.key()))
                .toList();

        return new SyncPackageDTO(
                SyncKeys.FORMAT, SyncKeys.VERSION, SyncKeys.SOURCE, Instant.now().toString(),
                contractDTOs, people, categories, monthDTOs, deletedContracts
        );
    }

    private SyncContractDTO toContractDTO(EmploymentContract contract, String key) {
        Object real = Hibernate.unproxy(contract);
        if (real instanceof EmploymentContractPj pj) {
            return new SyncContractDTO(key, "PJ", pj.getInitDate(), pj.getEndDate(), SyncKeys.money(pj.getHourlyRate()), null, null);
        }
        EmploymentContractClt clt = (EmploymentContractClt) real;
        return new SyncContractDTO(key, "CLT", clt.getInitDate(), clt.getEndDate(), null, SyncKeys.money(clt.getGrossSalary()), SyncKeys.money(clt.getNetSalary()));
    }

    private MonthData month(Map<YearMonth, MonthData> months, MonthlyBalance balance) {
        return months.computeIfAbsent(YearMonth.of(balance.getReferenceYear(), balance.getReferenceMonth()), ym -> new MonthData());
    }

    private static final class MonthData {
        private final List<SyncIncomeDTO> incomes = new ArrayList<>();
        private final List<SyncCostDTO> costs = new ArrayList<>();
        private final List<SyncPjWorkDTO> pjWorks = new ArrayList<>();
    }
}
