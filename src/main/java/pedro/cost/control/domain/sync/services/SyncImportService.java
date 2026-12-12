package pedro.cost.control.domain.sync.services;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.balance.services.MonthlyBalanceService;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.EmploymentContractClt;
import pedro.cost.control.domain.contract.entities.EmploymentContractPj;
import pedro.cost.control.domain.contract.entities.PjMonthlyWork;
import pedro.cost.control.domain.contract.repositories.EmploymentContractRepository;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.cost.category.entities.CostCategory;
import pedro.cost.control.domain.cost.category.repositories.CostCategoryRepository;
import pedro.cost.control.domain.cost.category.services.CostCategoryService;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.entities.CostDescription;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.services.CostDescriptionService;
import pedro.cost.control.domain.cost.share.entities.CostShare;
import pedro.cost.control.domain.cost.share.entities.CostSharePerson;
import pedro.cost.control.domain.cost.share.repositories.CostSharePersonRepository;
import pedro.cost.control.domain.cost.share.services.CostSharePersonService;
import pedro.cost.control.domain.income.entities.Income;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.domain.sync.dtos.SyncCategoryDTO;
import pedro.cost.control.domain.sync.dtos.SyncContractDTO;
import pedro.cost.control.domain.sync.dtos.SyncCostDTO;
import pedro.cost.control.domain.sync.dtos.SyncCostShareDTO;
import pedro.cost.control.domain.sync.dtos.SyncImportInputDTO;
import pedro.cost.control.domain.sync.dtos.SyncImportResultOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncIncomeDTO;
import pedro.cost.control.domain.sync.dtos.SyncMonthDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;
import pedro.cost.control.domain.sync.dtos.SyncPjWorkDTO;
import pedro.cost.control.domain.user.entities.User;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SyncImportService {

    private final EmploymentContractRepository employmentContractRepository;
    private final PjMonthlyWorkRepository pjMonthlyWorkRepository;
    private final IncomeRepository incomeRepository;
    private final CostRepository costRepository;
    private final CostSharePersonRepository costSharePersonRepository;
    private final CostDescriptionService costDescriptionService;
    private final CostSharePersonService costSharePersonService;
    private final CostCategoryService costCategoryService;
    private final CostCategoryRepository costCategoryRepository;
    private final MonthlyBalanceService monthlyBalanceService;
    private final EntityManager entityManager;

    @Transactional
    public SyncImportResultOutputDTO importPackage(SyncImportInputDTO input, User user) {
        SyncPackageDTO data = input.data();
        validatePackage(data);

        Long userId = user.getId();
        long peopleBefore = costSharePersonRepository.findAllWithUsageByUserId(userId, null).size();
        long categoriesBefore = costCategoryRepository.findAllByUserId(userId).size();
        boolean withCategories = data.categories() != null;

        if (withCategories) {
            importCategories(data.categories(), user);
        }

        List<EmploymentContract> localContracts = employmentContractRepository.findAllActiveByUserId(userId);
        Map<Long, String> localKeys = SyncKeys.contractKeys(localContracts);
        Map<String, EmploymentContract> contractsByKey = new HashMap<>();
        localContracts.forEach(contract -> contractsByKey.put(localKeys.get(contract.getId()), contract));

        int contractsCreated = 0;
        int contractsUpdated = 0;
        for (SyncContractDTO incoming : data.contracts()) {
            EmploymentContract local = contractsByKey.get(incoming.key());
            if (local == null) {
                contractsByKey.put(incoming.key(), createContract(incoming, user));
                contractsCreated++;
            } else if (input.updateContracts() && updateContract(local, incoming)) {
                contractsUpdated++;
            }
        }

        Set<String> selected = new HashSet<>();
        input.months().forEach(ref -> selected.add(monthKey(ref.year(), ref.month())));

        int monthsReplaced = 0;
        int incomesImported = 0;
        int costsImported = 0;
        for (SyncMonthDTO month : data.months()) {
            if (!selected.contains(monthKey(month.year(), month.month()))) continue;
            replaceMonth(month, contractsByKey, user, withCategories);
            monthsReplaced++;
            incomesImported += month.incomes().size();
            costsImported += month.costs().size();
        }

        entityManager.flush();
        long peopleAfter = costSharePersonRepository.findAllWithUsageByUserId(userId, null).size();
        long categoriesAfter = costCategoryRepository.findAllByUserId(userId).size();

        return new SyncImportResultOutputDTO(
                monthsReplaced,
                contractsCreated,
                contractsUpdated,
                incomesImported,
                costsImported,
                (int) (peopleAfter - peopleBefore),
                (int) (categoriesAfter - categoriesBefore)
        );
    }

    private void importCategories(List<SyncCategoryDTO> categories, User user) {
        for (SyncCategoryDTO incoming : categories) {
            CostCategory category = costCategoryService.resolve(null, incoming.name(), user);
            if (incoming.descriptions() == null) continue;
            for (String descriptionName : incoming.descriptions()) {
                if (descriptionName == null || descriptionName.isBlank()) continue;
                CostDescription description = costDescriptionService.resolve(null, descriptionName, user);
                description.setCostCategory(category);
            }
        }
    }

    private void validatePackage(SyncPackageDTO data) {
        if (!SyncKeys.FORMAT.equals(data.format())) {
            throw new BadRequestException("O arquivo não é um pacote de sincronização do controle de custos");
        }
        if (data.version() > SyncKeys.VERSION) {
            throw new BadRequestException("O arquivo foi gerado por uma versão mais nova do sistema");
        }

        Set<String> keys = new HashSet<>();
        for (SyncContractDTO contract : data.contracts()) {
            if (!keys.add(contract.key())) {
                throw new BadRequestException("Contrato repetido no arquivo: " + contract.key());
            }
            validateContract(contract);
        }

        Set<String> months = new HashSet<>();
        for (SyncMonthDTO month : data.months()) {
            if (!months.add(monthKey(month.year(), month.month()))) {
                throw new BadRequestException("Mês repetido no arquivo: " + month.month() + "/" + month.year());
            }
            for (SyncIncomeDTO income : month.incomes()) {
                if (income.contractKey() != null && !keys.contains(income.contractKey())) {
                    throw new BadRequestException("Renda \"" + income.description() + "\" aponta para um contrato que não está no arquivo");
                }
            }
            for (SyncPjWorkDTO work : month.pjWorks()) {
                if (!keys.contains(work.contractKey())) {
                    throw new BadRequestException("Dias úteis apontam para um contrato que não está no arquivo");
                }
            }
        }
    }

    private void validateContract(SyncContractDTO contract) {
        switch (contract.type()) {
            case "PJ" -> {
                if (contract.hourlyRate() == null) {
                    throw new BadRequestException("Contrato PJ sem valor por hora: " + contract.key());
                }
            }
            case "CLT" -> {
                if (contract.grossSalary() == null || contract.netSalary() == null) {
                    throw new BadRequestException("Contrato CLT sem salário: " + contract.key());
                }
            }
            default -> throw new BadRequestException("Tipo de contrato inválido: " + contract.type());
        }
    }

    private EmploymentContract createContract(SyncContractDTO incoming, User user) {
        EmploymentContract contract;
        if ("PJ".equals(incoming.type())) {
            EmploymentContractPj pj = new EmploymentContractPj();
            pj.setHourlyRate(incoming.hourlyRate());
            contract = pj;
        } else {
            EmploymentContractClt clt = new EmploymentContractClt();
            clt.setGrossSalary(incoming.grossSalary());
            clt.setNetSalary(incoming.netSalary());
            contract = clt;
        }
        contract.setInitDate(incoming.initDate());
        contract.setEndDate(incoming.endDate());
        contract.setUser(user);

        return employmentContractRepository.save(contract);
    }

    private boolean updateContract(EmploymentContract local, SyncContractDTO incoming) {
        boolean changed = !Objects.equals(local.getEndDate(), incoming.endDate());
        local.setEndDate(incoming.endDate());

        Object real = Hibernate.unproxy(local);
        if (real instanceof EmploymentContractPj pj) {
            changed |= !SyncKeys.sameMoney(pj.getHourlyRate(), incoming.hourlyRate());
            pj.setHourlyRate(incoming.hourlyRate());
        } else if (real instanceof EmploymentContractClt clt) {
            changed |= !SyncKeys.sameMoney(clt.getGrossSalary(), incoming.grossSalary());
            changed |= !SyncKeys.sameMoney(clt.getNetSalary(), incoming.netSalary());
            clt.setGrossSalary(incoming.grossSalary());
            clt.setNetSalary(incoming.netSalary());
        }

        if (changed) {
            employmentContractRepository.save(local);
        }
        return changed;
    }

    private void replaceMonth(SyncMonthDTO month, Map<String, EmploymentContract> contractsByKey, User user, boolean withCategories) {
        Long userId = user.getId();
        int year = month.year();
        int monthValue = month.month();

        costRepository.deleteAll(costRepository.findAllCostEntitiesByYearMonth(year, monthValue, userId));
        incomeRepository.deleteAll(incomeRepository.findAllVisibleByUserIdAndYearMonth(userId, year, monthValue));
        pjMonthlyWorkRepository.deleteAll(pjMonthlyWorkRepository.findAllActiveByUserIdAndYearMonth(userId, year, monthValue));
        entityManager.flush();

        MonthlyBalance balance = monthlyBalanceService.getOrCreateMonthlyBalance(year, monthValue, user);

        for (SyncPjWorkDTO work : month.pjWorks()) {
            PjMonthlyWork entity = new PjMonthlyWork();
            entity.setReferenceYear(year);
            entity.setReferenceMonth(monthValue);
            entity.setBusinessDays(work.businessDays());
            entity.setEmploymentContract(contractsByKey.get(work.contractKey()));
            pjMonthlyWorkRepository.save(entity);
        }

        for (SyncIncomeDTO incoming : month.incomes()) {
            Income income = new Income();
            income.setAmount(incoming.amount());
            income.setDescription(incoming.description().trim());
            income.setReferenceDate(incoming.referenceDate());
            income.setEmploymentContract(incoming.contractKey() == null ? null : contractsByKey.get(incoming.contractKey()));
            income.setMonthlyBalance(balance);
            income.setUser(user);
            income.setManualAmount(incoming.manualAmount());
            incomeRepository.save(income);
        }

        for (SyncCostDTO incoming : month.costs()) {
            CostDescription description = costDescriptionService.resolve(null, incoming.description(), user);
            if (withCategories) {
                description.setCostCategory(costCategoryService.resolve(null, incoming.category(), user));
            }
            Cost cost = Cost.builder()
                    .amount(incoming.amount())
                    .percentage(incoming.percentage())
                    .calculationType(incoming.calculationType())
                    .description(description.getName())
                    .costDescription(description)
                    .paid(incoming.paid())
                    .recurrent(incoming.recurrent())
                    .monthlyBalance(balance)
                    .user(user)
                    .build();

            for (SyncCostShareDTO share : incoming.shares()) {
                CostSharePerson person = costSharePersonService.resolve(null, share.person(), user);
                cost.getShares().add(CostShare.builder()
                        .cost(cost)
                        .person(person)
                        .amount(share.amount())
                        .reimbursed(share.reimbursed())
                        .build());
            }

            costRepository.save(cost);
        }
    }

    private static String monthKey(int year, int month) {
        return year + "-" + month;
    }
}
