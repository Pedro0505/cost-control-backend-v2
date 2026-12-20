package pedro.cost.control.domain.sync.services;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.ConflictException;
import pedro.cost.control.domain.balance.entities.MonthlyBalance;
import pedro.cost.control.domain.balance.services.MonthlyBalanceService;
import pedro.cost.control.domain.contract.entities.EmploymentContract;
import pedro.cost.control.domain.contract.entities.EmploymentContractClt;
import pedro.cost.control.domain.contract.entities.EmploymentContractPj;
import pedro.cost.control.domain.contract.entities.PjMonthlyWork;
import pedro.cost.control.domain.contract.repositories.EmploymentContractRepository;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.contract.services.ContractPeriod;
import pedro.cost.control.domain.contract.services.DeletedContractDataService;
import pedro.cost.control.domain.cost.category.entities.CostCategory;
import pedro.cost.control.domain.cost.category.repositories.CostCategoryRepository;
import pedro.cost.control.domain.cost.category.services.CostCategoryService;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.entities.CostDescription;
import pedro.cost.control.domain.cost.enums.CostCalculationType;
import pedro.cost.control.domain.cost.repositories.CostDescriptionRepository;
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
import pedro.cost.control.domain.sync.dtos.SyncContractRenameDTO;
import pedro.cost.control.domain.sync.dtos.SyncCostDTO;
import pedro.cost.control.domain.sync.dtos.SyncCostShareDTO;
import pedro.cost.control.domain.sync.dtos.SyncImportInputDTO;
import pedro.cost.control.domain.sync.dtos.SyncImportResultOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncMergeInputDTO;
import pedro.cost.control.domain.sync.dtos.SyncIncomeDTO;
import pedro.cost.control.domain.sync.dtos.SyncMonthDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;
import pedro.cost.control.domain.sync.dtos.SyncPjWorkDTO;
import pedro.cost.control.domain.user.entities.User;
import pedro.cost.control.domain.user.repositories.UserRepository;
import pedro.cost.control.utils.TextNormalizer;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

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
    private final UserRepository userRepository;
    private final CostDescriptionRepository costDescriptionRepository;
    private final DeletedContractDataService deletedContractDataService;
    private final SyncDeletedContractService syncDeletedContractService;
    private final SyncBackupService syncBackupService;
    private final SyncPendingMergeService syncPendingMergeService;

    @Transactional
    public SyncImportResultOutputDTO importPackage(SyncImportInputDTO input, User user) {
        SyncPackageDTO data = input.data();
        Set<String> selected = new HashSet<>();
        input.months().forEach(ref -> selected.add(monthKey(ref.year(), ref.month())));
        validatePackage(data, selected);

        Long userId = user.getId();
        userRepository.findByIdForUpdate(userId);
        Long backupId = syncBackupService.create(SyncBackupService.Reason.IMPORT, userId);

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

        Set<EmploymentContract> touched = new HashSet<>();
        if (input.renameContracts() != null) {
            input.renameContracts().forEach(rename -> touched.add(renameContract(rename, data, contractsByKey, user)));
        }

        int contractsCreated = 0;
        int contractsUpdated = 0;
        for (SyncContractDTO incoming : data.contracts()) {
            EmploymentContract local = contractsByKey.get(incoming.key());
            if (local == null) {
                EmploymentContract created = createContract(incoming, user);
                contractsByKey.put(incoming.key(), created);
                touched.add(created);
                contractsCreated++;
            } else if (input.updateContracts() && updateContract(local, incoming)) {
                touched.add(local);
                contractsUpdated++;
            }
        }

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
        int contractsDeleted = 0;
        for (String key : input.deleteContracts() == null ? List.<String>of() : input.deleteContracts()) {
            deleteContract(key, data, contractsByKey, user);
            contractsDeleted++;
        }

        validateTouchedContracts(touched, userId);

        entityManager.flush();
        syncBackupService.complete(backupId, userId);
        long peopleAfter = costSharePersonRepository.findAllWithUsageByUserId(userId, null).size();
        long categoriesAfter = costCategoryRepository.findAllByUserId(userId).size();

        return new SyncImportResultOutputDTO(
                monthsReplaced,
                contractsCreated,
                contractsUpdated,
                contractsDeleted,
                incomesImported,
                costsImported,
                (int) (peopleAfter - peopleBefore),
                (int) (categoriesAfter - categoriesBefore)
        );
    }

    @Transactional
    public SyncImportResultOutputDTO merge(SyncMergeInputDTO input, User user) {
        SyncImportResultOutputDTO result = importPackage(input.computer(), user);

        if (input.computer().data().people() != null) {
            input.computer().data().people().forEach(name -> costSharePersonService.resolve(null, name, user));
        }

        syncPendingMergeService.store(user.getId(), input.deviceBase(), input.device());

        return result;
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

    @Transactional
    public void restoreBackup(Long backupId, User user) {
        Long userId = user.getId();
        userRepository.findByIdForUpdate(userId);
        SyncBackupService.StoredBackup backup = syncBackupService.load(backupId, userId);
        Long restoreBackupId = syncBackupService.create(SyncBackupService.Reason.RESTORE, userId);
        syncPendingMergeService.clear(userId);
        SyncPackageDTO data = backup.data();

        deletedContractDataService.discardDeletedSince(backup.createdAt(), userId);
        costRepository.deleteAll(costRepository.findAllVisibleByUserId(userId));
        incomeRepository.deleteAll(incomeRepository.findAllVisibleByUserId(userId));
        pjMonthlyWorkRepository.deleteAll(pjMonthlyWorkRepository.findAllActiveByUserId(userId));
        entityManager.flush();
        employmentContractRepository.deleteAll(employmentContractRepository.findAllActiveByUserId(userId));
        costDescriptionRepository.findAllByUserId(userId).forEach(description -> description.setCostCategory(null));
        entityManager.flush();

        importCategories(data.categories(), user);

        Map<String, EmploymentContract> contractsByKey = new HashMap<>();
        data.contracts().forEach(contract -> contractsByKey.put(contract.key(), createContract(contract, user)));
        data.months().forEach(month -> replaceMonth(month, contractsByKey, user, true));
        syncDeletedContractService.replaceAll(data.deletedContracts(), user);
        entityManager.flush();

        removeCatalogEntriesMissingFrom(data, userId);
        entityManager.flush();
        syncBackupService.complete(restoreBackupId, userId);
    }

    private void removeCatalogEntriesMissingFrom(SyncPackageDTO data, Long userId) {
        Set<String> categories = data.categories().stream().map(category -> TextNormalizer.key(category.name())).collect(Collectors.toSet());
        costCategoryRepository.findAllByUserId(userId).stream()
                .filter(category -> !categories.contains(TextNormalizer.key(category.getName())))
                .forEach(costCategoryRepository::delete);

        Set<String> people = data.people().stream().map(TextNormalizer::key).collect(Collectors.toSet());
        costSharePersonRepository.findAllWithUsageByUserId(userId, null).stream()
                .filter(person -> person.getUsageCount() == 0 && !people.contains(TextNormalizer.key(person.getName())))
                .forEach(person -> costSharePersonRepository.deleteById(person.getId()));
    }

    private EmploymentContract renameContract(SyncContractRenameDTO rename, SyncPackageDTO data, Map<String, EmploymentContract> contractsByKey, User user) {
        SyncContractDTO target = data.contracts().stream()
                .filter(contract -> contract.key().equals(rename.to()))
                .findFirst()
                .orElseThrow(SyncImportService::outdatedPreview);
        EmploymentContract local = contractsByKey.get(rename.from());

        if (local == null || contractsByKey.containsKey(rename.to()) || !SyncKeys.typeOf(local).name().equals(target.type())) {
            throw outdatedPreview();
        }

        String previousKey = SyncKeys.contractKey(local);
        local.setInitDate(target.initDate());
        employmentContractRepository.save(local);
        syncDeletedContractService.recordRename(previousKey, SyncKeys.contractKey(local), user);
        contractsByKey.remove(rename.from());
        contractsByKey.put(rename.to(), local);

        return local;
    }

    private void deleteContract(String key, SyncPackageDTO data, Map<String, EmploymentContract> contractsByKey, User user) {
        EmploymentContract local = contractsByKey.remove(key);

        if (local == null || data.contracts().stream().anyMatch(contract -> contract.key().equals(key))) {
            throw outdatedPreview();
        }

        syncDeletedContractService.recordDeletion(SyncKeys.contractKey(local), user);
        deletedContractDataService.softDelete(local, user.getId());
    }

    private static ConflictException outdatedPreview() {
        return new ConflictException("Os contratos mudaram desde que a prévia foi aberta. Abra a prévia de novo antes de sincronizar");
    }

    private void validateTouchedContracts(Set<EmploymentContract> touched, Long userId) {
        List<EmploymentContract> active = employmentContractRepository.findAllActiveByUserId(userId);

        for (EmploymentContract contract : active) {
            if (touched.stream().noneMatch(other -> other.getId().equals(contract.getId()))) continue;

            if (contract.getEndDate() != null && contract.getEndDate().isBefore(contract.getInitDate())) {
                throw new ConflictException("O contrato " + describe(contract)
                        + " terminaria antes de começar. Marque para atualizar os contratos existentes. Nada foi alterado");
            }

            active.stream()
                    .filter(other -> !other.getId().equals(contract.getId()))
                    .filter(other -> ContractPeriod.overlaps(contract.getInitDate(), contract.getEndDate(), other.getInitDate(), other.getEndDate()))
                    .findFirst()
                    .ifPresent(other -> {
                        throw new ConflictException("Os contratos " + describe(contract) + " e " + describe(other)
                                + " ficariam ativos ao mesmo tempo. Marque para atualizar os contratos existentes ou ajuste as datas em um dos lados. Nada foi alterado");
                    });

            boolean hasIncomeOutside = incomeRepository.findAllByEmploymentContractId(contract.getId()).stream()
                    .anyMatch(income -> !ContractPeriod.contains(contract, income.getReferenceDate()));
            if (hasIncomeOutside) {
                throw new ConflictException("O contrato " + describe(contract)
                        + " ficaria com rendas fora do novo período. Marque também os meses dessas rendas ou ajuste as datas. Nada foi alterado");
            }
        }
    }

    private static String describe(EmploymentContract contract) {
        return SyncKeys.typeOf(contract).name() + " desde " + contract.getInitDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private void validatePackage(SyncPackageDTO data, Set<String> selected) {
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
            if (selected.contains(monthKey(month.year(), month.month()))) {
                validateMonth(month);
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

    private void validateMonth(SyncMonthDTO month) {
        String label = String.format("%02d/%d", month.month(), month.year());

        for (SyncIncomeDTO income : month.incomes()) {
            if (!YearMonth.from(income.referenceDate()).equals(YearMonth.of(month.year(), month.month()))) {
                throw new BadRequestException("A renda \"" + income.description() + "\" tem uma data fora do mês " + label);
            }
        }

        Set<String> workKeys = new HashSet<>();
        for (SyncPjWorkDTO work : month.pjWorks()) {
            if (!workKeys.add(work.contractKey())) {
                throw new BadRequestException("Os dias úteis de um contrato aparecem repetidos no mês " + label);
            }
        }

        for (SyncCostDTO cost : month.costs()) {
            Set<String> people = new HashSet<>();
            BigDecimal shared = BigDecimal.ZERO;
            for (SyncCostShareDTO share : cost.shares()) {
                if (!people.add(TextNormalizer.key(share.person()))) {
                    throw new BadRequestException("A pessoa \"" + share.person() + "\" aparece mais de uma vez no gasto \"" + cost.description() + "\" de " + label);
                }
                shared = shared.add(share.amount());
            }
            if (cost.calculationType() == CostCalculationType.FIXED && shared.compareTo(cost.amount()) > 0) {
                throw new BadRequestException("As partes das outras pessoas passam do valor do gasto \"" + cost.description() + "\" de " + label);
            }
        }
    }

    private void validateContract(SyncContractDTO contract) {
        if (contract.endDate() != null && contract.endDate().isBefore(contract.initDate())) {
            throw new BadRequestException("O contrato " + contract.key() + " termina antes de começar");
        }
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

        EmploymentContract saved = employmentContractRepository.save(contract);
        syncDeletedContractService.clear(SyncKeys.contractKey(saved), user.getId());

        return saved;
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
                    .paymentDate(incoming.paymentDate())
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
