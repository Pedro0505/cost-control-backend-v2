package pedro.cost.control.e2e;

import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import pedro.cost.control.builders.dto.TestUser;
import pedro.cost.control.domain.balance.repositories.MonthlyBalanceRepository;
import pedro.cost.control.domain.contract.repositories.EmploymentContractCltRepository;
import pedro.cost.control.domain.contract.repositories.EmploymentContractPjRepository;
import pedro.cost.control.domain.contract.repositories.EmploymentContractRepository;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.cost.category.repositories.CostCategoryRepository;
import pedro.cost.control.domain.cost.repositories.CostDescriptionRepository;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.repositories.CostSharePersonRepository;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.domain.sync.repositories.SyncDeletedContractRepository;
import pedro.cost.control.helpers.BaseE2ETest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncE2ETest extends BaseE2ETest {

    private static final String EXPORT = "/api/v2/sync/export";
    private static final String BACKUPS = "/api/v2/sync/backups";
    private static final String MERGE = "/api/v2/sync/merge";
    private static final String IMPORT = "/api/v2/sync/import";

    @Autowired private CostRepository costRepository;
    @Autowired private CostSharePersonRepository costSharePersonRepository;
    @Autowired private CostDescriptionRepository costDescriptionRepository;
    @Autowired private CostCategoryRepository costCategoryRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private PjMonthlyWorkRepository pjMonthlyWorkRepository;
    @Autowired private MonthlyBalanceRepository monthlyBalanceRepository;
    @Autowired private EmploymentContractRepository employmentContractRepository;
    @Autowired private EmploymentContractPjRepository employmentContractPjRepository;
    @Autowired private EmploymentContractCltRepository employmentContractCltRepository;
    @Autowired private SyncDeletedContractRepository syncDeletedContractRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private TestUser user;
    private TestUser otherUser;

    @BeforeAll
    void createUsers() {
        user = authHelper.createUser("syncUser", "syncuser@test.com");
        otherUser = authHelper.createUser("syncOtherUser", "syncotheruser@test.com");
    }

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        costRepository.deleteAll();
        costSharePersonRepository.deleteAll();
        costDescriptionRepository.deleteAll();
        costCategoryRepository.deleteAll();
        incomeRepository.deleteAll();
        pjMonthlyWorkRepository.deleteAll();
        monthlyBalanceRepository.deleteAll();
        employmentContractPjRepository.deleteAll();
        employmentContractCltRepository.deleteAll();
        employmentContractRepository.deleteAll();
        syncDeletedContractRepository.deleteAll();
        jdbcTemplate.update("delete from sync_backup");
        jdbcTemplate.update("delete from sync_pending_merge");
    }

    @Test
    void exportShouldDescribeContractsAndMonthsWithStableKeys() {
        seedUserData();

        JsonPath export = authenticatedRequest(user).when().get(EXPORT)
                .then().statusCode(200)
                .body("format", equalTo("cost-control-sync"))
                .body("version", equalTo(2))
                .body("contracts.size()", equalTo(1))
                .body("contracts[0].key", equalTo("CLT:2026-01-01"))
                .body("contracts[0].netSalary", equalTo("5000.00"))
                .body("months.size()", equalTo(1))
                .body("months[0].year", equalTo(2026))
                .body("months[0].month", equalTo(1))
                .body("months[0].incomes[0].contractKey", equalTo("CLT:2026-01-01"))
                .body("months[0].incomes[0].amount", equalTo("5000.00"))
                .body("months[0].costs[0].description", equalTo("Mercado"))
                .body("months[0].costs[0].shares[0].person", equalTo("Maria"))
                .body("months[0].costs[0].shares[0].amount", equalTo("300.00"))
                .body("months[0].costs[0].category", equalTo("Alimentação"))
                .body("categories[0].name", equalTo("Alimentação"))
                .body("categories[0].descriptions[0]", equalTo("Mercado"))
                .extract().jsonPath();

        assertThat(export.getList("people", String.class)).containsExactly("Maria");
    }

    @Test
    void importAndExportShouldCarryCostPaymentDate() {
        Map<String, Object> withDate = cost("100.00", List.of());
        withDate.put("paymentDate", "2026-06-10");
        importMonth(withDate).statusCode(200);

        authenticatedRequest(user).when().get(EXPORT)
                .then().statusCode(200)
                .body("months[0].month", equalTo(5))
                .body("months[0].costs[0].paymentDate", equalTo("2026-06-10"));

        importMonth(cost("100.00", List.of())).statusCode(200);

        assertThat(export().getString("months[0].costs[0].paymentDate")).isNull();
    }

    @Test
    void importShouldCreateContractsAndReplaceOnlySelectedMonths() {
        seedUserData();
        Map<String, Object> data = authenticatedRequest(user).when().get(EXPORT)
                .then().statusCode(200).extract().jsonPath().getMap("$");

        authenticatedRequest(otherUser).contentType("application/json")
                .body(Map.of("data", data, "months", List.of(Map.of("year", 2026, "month", 1)), "updateContracts", true))
                .when().post(IMPORT)
                .then().statusCode(200)
                .body("monthsReplaced", equalTo(1))
                .body("contractsCreated", equalTo(1))
                .body("incomesImported", equalTo(1))
                .body("costsImported", equalTo(1))
                .body("peopleCreated", equalTo(1));

        JsonPath imported = authenticatedRequest(otherUser).when().get(EXPORT)
                .then().statusCode(200).extract().jsonPath();
        assertThat(imported.getString("contracts[0].key")).isEqualTo("CLT:2026-01-01");
        assertThat(imported.getString("months[0].costs[0].description")).isEqualTo("Mercado");
        assertThat(imported.getString("months[0].costs[0].shares[0].person")).isEqualTo("Maria");
        assertThat(imported.getString("months[0].costs[0].category")).isEqualTo("Alimentação");
        assertThat(imported.getString("categories[0].name")).isEqualTo("Alimentação");
        assertThat(imported.getString("months[0].incomes[0].amount")).isEqualTo("5000.00");

        authenticatedRequest(otherUser).contentType("application/json")
                .body(Map.of("data", data, "months", List.of(Map.of("year", 2026, "month", 1)), "updateContracts", true))
                .when().post(IMPORT)
                .then().statusCode(200)
                .body("contractsCreated", equalTo(0))
                .body("peopleCreated", equalTo(0));

        authenticatedRequest(otherUser).when().get(EXPORT)
                .then().statusCode(200)
                .body("contracts.size()", equalTo(1))
                .body("months[0].incomes.size()", equalTo(1))
                .body("months[0].costs.size()", equalTo(1));

        authenticatedRequest(user).when().get(EXPORT)
                .then().statusCode(200)
                .body("months[0].costs.size()", equalTo(1));
    }

    @Test
    void importShouldKeepMonthsThatWereNotSelected() {
        seedUserData();
        Map<String, Object> data = authenticatedRequest(user).when().get(EXPORT)
                .then().statusCode(200).extract().jsonPath().getMap("$");

        authenticatedRequest(user).contentType("application/json")
                .body(Map.of("data", data, "months", List.of(), "updateContracts", false))
                .when().post(IMPORT)
                .then().statusCode(200)
                .body("monthsReplaced", equalTo(0))
                .body("contractsCreated", equalTo(0));

        authenticatedRequest(user).when().get(EXPORT)
                .then().statusCode(200)
                .body("months[0].costs.size()", equalTo(1));
    }

    @Test
    void importShouldRejectFilesFromOtherFormats() {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "data": { "format": "other", "version": 1, "contracts": [], "months": [] }, "months": [], "updateContracts": false }
                        """)
                .when().post(IMPORT)
                .then().statusCode(400);
    }

    @Test
    void importShouldRejectContractsThatWouldOverlap() {
        seedUserData();

        importInto(packageOf(List.of(clt("2026-03-01")), List.of()), List.of(), List.of(), List.of())
                .statusCode(409)
                .body("message", containsString("ativos ao mesmo tempo"));

        JsonPath export = export();
        assertThat(export.getList("contracts.key", String.class)).containsExactly("CLT:2026-01-01");
        assertThat(jdbcTemplate.queryForObject("select count(*) from sync_backup", Long.class)).isZero();
    }

    @Test
    void importShouldRejectInvalidCosts() {
        Map<String, Object> maria = Map.of("person", "José", "amount", "10.00", "reimbursed", false);
        Map<String, Object> mariaAgain = Map.of("person", "JOSE", "amount", "10.00", "reimbursed", false);

        importMonth(cost("-1.00", List.of())).statusCode(400);
        importMonth(cost("100.00", List.of(maria, mariaAgain))).statusCode(400).body("message", containsString("mais de uma vez"));
        importMonth(cost("5.00", List.of(maria))).statusCode(400).body("message", containsString("passam do valor"));
        importMonth(cost("100.00", List.of(maria))).statusCode(200);
    }

    @Test
    void importShouldTreatAccentsAsTheSameName() {
        importMonth(cost("100.00", List.of(Map.of("person", "José", "amount", "10.00", "reimbursed", false)))).statusCode(200);
        importMonth(cost("100.00", List.of(Map.of("person", "Jose", "amount", "10.00", "reimbursed", false))))
                .statusCode(200)
                .body("peopleCreated", equalTo(0));

        assertThat(export().getList("people", String.class)).containsExactly("José");
    }

    @Test
    void contractDeletionShouldBeExportedAndAppliedWithBackup() {
        seedUserData();
        JsonPath before = export();

        importInto(packageOf(List.of(), List.of()), List.of(), List.of("CLT:2026-01-01"), List.of())
                .statusCode(200)
                .body("contractsDeleted", equalTo(1));

        JsonPath deleted = export();
        assertThat(deleted.getList("contracts")).isEmpty();
        assertThat(deleted.getList("months")).isEmpty();
        assertThat(deleted.getString("deletedContracts[0].key")).isEqualTo("CLT:2026-01-01");

        Integer backupId = authenticatedRequest(user).when().get(BACKUPS).then().statusCode(200).extract().path("[0].id");
        authenticatedRequest(otherUser).when().get(BACKUPS + "/" + backupId).then().statusCode(404);
        JsonPath details = authenticatedRequest(user).when().get(BACKUPS + "/" + backupId).then().statusCode(200).extract().jsonPath();
        assertThat(details.getList("before.contracts")).isEqualTo(before.getList("contracts"));
        assertThat(details.getList("after.contracts")).isEmpty();
        assertThat(details.getString("after.deletedContracts[0].key")).isEqualTo("CLT:2026-01-01");

        restoreLatestBackup();

        JsonPath restored = export();
        assertThat(restored.getList("contracts")).isEqualTo(before.getList("contracts"));
        assertThat(restored.getList("months")).isEqualTo(before.getList("months"));
        assertThat(restored.getList("categories")).isEqualTo(before.getList("categories"));
        assertThat(restored.getList("people")).isEqualTo(before.getList("people"));
        assertThat(restored.getList("deletedContracts")).isEmpty();
        assertThat(employmentContractRepository.count()).isEqualTo(1);
        assertThat(costRepository.count()).isEqualTo(1);

        authenticatedRequest(user).when().get(BACKUPS).then().statusCode(200)
                .body("reason", contains("RESTORE", "IMPORT"));
        authenticatedRequest(otherUser).when().get(BACKUPS).then().statusCode(200).body("size()", equalTo(0));
    }

    @Test
    void restoreShouldUndoContractsMonthsAndCatalogsCreatedByImport() {
        importMonth(cost("100.00", List.of(Map.of("person", "José", "amount", "10.00", "reimbursed", false)))).statusCode(200);
        assertThat(export().getList("months")).hasSize(1);

        restoreLatestBackup();

        JsonPath restored = export();
        assertThat(restored.getList("months")).isEmpty();
        assertThat(restored.getList("people")).isEmpty();
        assertThat(restored.getList("categories")).isEmpty();
    }

    @Test
    void renamedContractShouldKeepItsDataAndLeaveATrace() {
        seedUserData();

        importInto(packageOf(List.of(clt("2025-12-01")), List.of()), List.of(), List.of(), List.of(Map.of("from", "CLT:2026-01-01", "to", "CLT:2025-12-01")))
                .statusCode(200)
                .body("contractsCreated", equalTo(0));

        JsonPath export = export();
        assertThat(export.getList("contracts.key", String.class)).containsExactly("CLT:2025-12-01");
        assertThat(export.getString("months[0].incomes[0].contractKey")).isEqualTo("CLT:2025-12-01");
        assertThat(export.getString("deletedContracts[0].replacedBy")).isEqualTo("CLT:2025-12-01");

        importInto(packageOf(List.of(clt("2026-02-01")), List.of()), List.of(), List.of(), List.of(Map.of("from", "CLT:2025-12-01", "to", "CLT:2026-02-01")))
                .statusCode(409)
                .body("message", containsString("rendas fora"));
    }

    @Test
    void deletingAndRecreatingAContractShouldUpdateTheTrace() {
        seedUserData();
        Integer id = authenticatedRequest(user).when().get("/api/v2/contracts?page=0&size=5").then().extract().path("content[0].id");
        authenticatedRequest(user).when().delete("/api/v2/contracts/" + id).then().statusCode(204);
        assertThat(export().getString("deletedContracts[0].key")).isEqualTo("CLT:2026-01-01");

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "netSalary": 5000, "grossSalary": 5000, "contractInitDate": "2026-01-01", "contractEndDate": null }
                        """)
                .when().post("/api/v2/contracts/employment/clt?deletedDataAction=REUSE")
                .then().statusCode(201);
        assertThat(export().getList("deletedContracts")).isEmpty();
    }

    @Test
    void mergeShouldApplyOnTheComputerAndWaitForTheDevice() {
        seedUserData();
        Map<String, Object> merged = packageOf(List.of(clt("2026-01-01")), List.of(month(5, List.of(cost("80.00", List.of()))), month(1, List.of())));
        Map<String, Object> computer = importInput(merged, List.of(monthRef(5), monthRef(1)));
        Map<String, Object> device = importInput(merged, List.of(monthRef(1)));
        Map<String, Object> base = packageOf(List.of(clt("2026-01-01")), List.of(month(5, List.of(cost("80.00", List.of())))));

        authenticatedRequest(user).when().get(MERGE).then().statusCode(204);
        authenticatedRequest(user).contentType("application/json")
                .body(Map.of("computer", computer, "device", device, "deviceBase", base))
                .when().post(MERGE)
                .then().statusCode(200)
                .body("monthsReplaced", equalTo(2));

        JsonPath export = export();
        assertThat(export.getList("months.month", Integer.class)).containsExactly(5);
        assertThat(export.getString("months[0].costs[0].amount")).isEqualTo("80.00");
        assertThat(export.getList("people", String.class)).contains("Ana");

        authenticatedRequest(otherUser).when().get(MERGE).then().statusCode(204);
        authenticatedRequest(user).when().get(MERGE).then().statusCode(200)
                .body("input.months.month", contains(1))
                .body("input.updateContracts", equalTo(true))
                .body("base.months[0].costs[0].amount", equalTo("80.00"));

        authenticatedRequest(user).when().delete(MERGE).then().statusCode(204);
        authenticatedRequest(user).when().get(MERGE).then().statusCode(204);
    }

    @Test
    void rejectedMergeShouldNotReachTheDeviceAndRestoreShouldCancelIt() {
        seedUserData();
        Map<String, Object> valid = importInput(packageOf(List.of(clt("2026-01-01")), List.of()), List.of());
        Map<String, Object> overlapping = importInput(packageOf(List.of(clt("2026-01-01"), clt("2026-03-01")), List.of()), List.of());

        authenticatedRequest(user).contentType("application/json")
                .body(Map.of("computer", overlapping, "device", overlapping, "deviceBase", packageOf(List.of(), List.of())))
                .when().post(MERGE).then().statusCode(409);
        authenticatedRequest(user).when().get(MERGE).then().statusCode(204);

        authenticatedRequest(user).contentType("application/json")
                .body(Map.of("computer", valid, "device", valid, "deviceBase", packageOf(List.of(), List.of())))
                .when().post(MERGE).then().statusCode(200);
        authenticatedRequest(user).when().get(MERGE).then().statusCode(200);

        restoreLatestBackup();
        authenticatedRequest(user).when().get(MERGE).then().statusCode(204);
    }

    private static Map<String, Object> importInput(Map<String, Object> data, List<?> months) {
        Map<String, Object> withPeople = new HashMap<>(data);
        withPeople.put("people", List.of("Ana"));
        return Map.of("data", withPeople, "months", months, "updateContracts", true, "deleteContracts", List.of(), "renameContracts", List.of());
    }

    private static Map<String, Object> monthRef(int month) {
        return Map.of("year", 2026, "month", month);
    }

    private static Map<String, Object> month(int month, List<?> costs) {
        return Map.of("year", 2026, "month", month, "incomes", List.of(), "costs", costs, "pjWorks", List.of());
    }

    private JsonPath export() {
        return authenticatedRequest(user).when().get(EXPORT).then().statusCode(200).extract().jsonPath();
    }

    private void restoreLatestBackup() {
        Integer id = authenticatedRequest(user).when().get(BACKUPS).then().statusCode(200).extract().path("[0].id");
        authenticatedRequest(otherUser).when().post(BACKUPS + "/" + id + "/restore").then().statusCode(404);
        authenticatedRequest(user).when().post(BACKUPS + "/" + id + "/restore").then().statusCode(204);
    }

    private ValidatableResponse importMonth(Map<String, Object> cost) {
        Map<String, Object> month = Map.of("year", 2026, "month", 5, "incomes", List.of(), "costs", List.of(cost), "pjWorks", List.of());

        return importInto(packageOf(List.of(), List.of(month)), List.of(Map.of("year", 2026, "month", 5)), List.of(), List.of());
    }

    private ValidatableResponse importInto(Map<String, Object> data, List<?> months, List<String> deletions, List<?> renames) {
        return authenticatedRequest(user).contentType("application/json")
                .body(Map.of("data", data, "months", months, "updateContracts", true, "deleteContracts", deletions, "renameContracts", renames))
                .when().post(IMPORT)
                .then();
    }

    private static Map<String, Object> packageOf(List<?> contracts, List<?> months) {
        return Map.of("format", "cost-control-sync", "version", 2, "source", "app", "contracts", contracts, "people", List.of(), "months", months);
    }

    private static Map<String, Object> clt(String initDate) {
        return Map.of("key", "CLT:" + initDate, "type", "CLT", "initDate", initDate, "grossSalary", "5000.00", "netSalary", "5000.00");
    }

    private static Map<String, Object> cost(String amount, List<?> shares) {
        Map<String, Object> cost = new HashMap<>();
        cost.put("description", "Água");
        cost.put("amount", amount);
        cost.put("percentage", "0.00");
        cost.put("calculationType", "FIXED");
        cost.put("paid", false);
        cost.put("recurrent", false);
        cost.put("shares", shares);
        return cost;
    }

    private void seedUserData() {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "netSalary": 5000, "grossSalary": 5000, "contractInitDate": "2026-01-01", "contractEndDate": null }
                        """)
                .when().post("/api/v2/contracts/employment/clt")
                .then().statusCode(201);

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário", "referenceDate": "2026-01-05", "contractType": "CLT", "amount": 5000 }
                        """)
                .when().post("/api/v2/incomes")
                .then().statusCode(201);

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        {
                          "description": "Mercado",
                          "applyCategory": true,
                          "categoryName": "Alimentação",
                          "calculationType": "FIXED",
                          "amount": 1000,
                          "percentage": 0,
                          "recurrent": true,
                          "paid": false,
                          "referenceYear": 2026,
                          "referenceMonth": 1,
                          "shares": [ { "personName": "Maria", "amount": 300 } ]
                        }
                        """)
                .when().post("/api/v2/cost")
                .then().statusCode(201);
    }
}
