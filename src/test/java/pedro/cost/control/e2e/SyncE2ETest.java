package pedro.cost.control.e2e;

import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
import pedro.cost.control.helpers.BaseE2ETest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncE2ETest extends BaseE2ETest {

    private static final String EXPORT = "/api/v2/sync/export";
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
