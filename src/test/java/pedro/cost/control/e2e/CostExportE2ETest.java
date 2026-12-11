package pedro.cost.control.e2e;

import org.hamcrest.FeatureMatcher;
import org.hamcrest.Matcher;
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
import pedro.cost.control.domain.cost.repositories.CostDescriptionRepository;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.repositories.CostSharePersonRepository;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.helpers.BaseE2ETest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CostExportE2ETest extends BaseE2ETest {

    private static final String COSTS = "/api/v2/cost";
    private static final String EXPORT = "/api/v2/cost/export";

    @Autowired private CostRepository costRepository;
    @Autowired private CostSharePersonRepository costSharePersonRepository;
    @Autowired private CostDescriptionRepository costDescriptionRepository;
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
        user = authHelper.createUser("exportUser", "exportuser@test.com");
        otherUser = authHelper.createUser("exportOtherUser", "exportotheruser@test.com");
    }

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        costRepository.deleteAll();
        costSharePersonRepository.deleteAll();
        costDescriptionRepository.deleteAll();
        incomeRepository.deleteAll();
        pjMonthlyWorkRepository.deleteAll();
        monthlyBalanceRepository.deleteAll();
        employmentContractPjRepository.deleteAll();
        employmentContractCltRepository.deleteAll();
        employmentContractRepository.deleteAll();
    }

    @Test
    void previewShouldListMonthsWithIncomeRecalculatingPercentageAndFlaggingDuplicates() {
        createContract();
        createIncome("2026-01-05", 5000);
        createIncome("2026-02-05", 4000);
        createIncome("2026-03-05", 6000);

        Integer costId = createCost(1, "Academia", "PERCENTAGE", 10, 0, false, "");
        createCost(3, "academia ", "PERCENTAGE", 5, 0, false, "");

        authenticatedRequest(user).queryParam("costId", costId)
                .when().get(EXPORT + "/preview")
                .then().statusCode(200)
                .body("sourceCostId", equalTo(costId))
                .body("sourceReferenceMonth", equalTo(1))
                .body("sourceAmount", money(500))
                .body("targets.size()", equalTo(2))
                .body("targets[0].referenceMonth", equalTo(2))
                .body("targets[0].targetIncome", money(4000))
                .body("targets[0].amount", money(400))
                .body("targets[0].status", equalTo("AVAILABLE"))
                .body("targets[1].referenceMonth", equalTo(3))
                .body("targets[1].amount", money(600))
                .body("targets[1].status", equalTo("DUPLICATE"));

        authenticatedRequest(otherUser).queryParam("costId", costId)
                .when().get(EXPORT + "/preview")
                .then().statusCode(404);
    }

    @Test
    void exportShouldCreateCostInEachTargetKeepingSharesAndSkippingDuplicates() {
        createContract();
        createIncome("2026-01-05", 5000);
        createIncome("2026-02-05", 4000);
        createIncome("2026-03-05", 6000);
        createIncome("2026-04-05", 1000);

        Integer costId = createCost(1, "Escola", "PERCENTAGE", 10, 0, false,
                ", \"shares\": [ { \"personName\": \"Maria\", \"amount\": 150, \"reimbursed\": true } ]");
        createCost(3, "Escola", "PERCENTAGE", 10, 0, false, "");

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "costId": %d, "targets": [
                          { "referenceYear": 2026, "referenceMonth": 4 },
                          { "referenceYear": 2026, "referenceMonth": 2 },
                          { "referenceYear": 2026, "referenceMonth": 3 },
                          { "referenceYear": 2026, "referenceMonth": 2 }
                        ] }
                        """.formatted(costId))
                .when().post(EXPORT)
                .then().statusCode(201)
                .body("createdCount", equalTo(1))
                .body("skippedCount", equalTo(2))
                .body("targets.size()", equalTo(3))
                .body("targets[0].referenceMonth", equalTo(2))
                .body("targets[0].status", equalTo("CREATED"))
                .body("targets[0].amount", money(400))
                .body("targets[1].status", equalTo("DUPLICATE"))
                .body("targets[1].costId", nullValue())
                .body("targets[2].referenceMonth", equalTo(4))
                .body("targets[2].status", equalTo("SHARES_EXCEED_AMOUNT"))
                .body("targets[2].amount", money(100));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 2)
                .when().get(COSTS)
                .then().statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].amount", money(400))
                .body("[0].percentage", money(10))
                .body("[0].paid", equalTo(false))
                .body("[0].recurrent", equalTo(false))
                .body("[0].sharedAmount", money(150))
                .body("[0].shares[0].reimbursed", equalTo(false));

        // exportar de novo para o mesmo mês não duplica
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "costId": %d, "targets": [ { "referenceYear": 2026, "referenceMonth": 2 } ] }
                        """.formatted(costId))
                .when().post(EXPORT)
                .then().statusCode(201)
                .body("createdCount", equalTo(0))
                .body("targets[0].status", equalTo("DUPLICATE"));
    }

    @Test
    void exportShouldRejectInvalidTargetsWithoutCreatingAnything() {
        createContract();
        createIncome("2026-01-05", 5000);
        createIncome("2026-02-05", 5000);

        Integer costId = createCost(1, "Internet", "FIXED", 0, 120, false, "");

        // mês de origem como destino
        exportTo(costId, 1).then().statusCode(400);
        // mês sem renda
        exportTo(costId, 5).then().statusCode(400);
        // lista vazia
        authenticatedRequest(user).contentType("application/json")
                .body("{ \"costId\": %d, \"targets\": [] }".formatted(costId))
                .when().post(EXPORT).then().statusCode(400);
        // mês inválido
        exportTo(costId, 13).then().statusCode(400);
        // custo de outro usuário
        authenticatedRequest(otherUser).contentType("application/json")
                .body("{ \"costId\": %d, \"targets\": [ { \"referenceYear\": 2026, \"referenceMonth\": 2 } ] }".formatted(costId))
                .when().post(EXPORT).then().statusCode(404);

        assertThat(costRepository.count()).isEqualTo(1);

        exportTo(costId, 2).then().statusCode(201)
                .body("targets[0].status", equalTo("CREATED"))
                .body("targets[0].amount", money(120));
    }

    private io.restassured.response.Response exportTo(Integer costId, int month) {
        return authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "costId": %d, "targets": [ { "referenceYear": 2026, "referenceMonth": %d } ] }
                        """.formatted(costId, month))
                .when().post(EXPORT);
    }

    private Integer createCost(int month, String description, String type, int percentage, int amount, boolean recurrent, String extra) {
        return authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "%s", "referenceMonth": %d, "referenceYear": 2026, "calculationType": "%s",
                          "percentage": %d, "amount": %d, "recurrent": %b, "paid": true %s }
                        """.formatted(description, month, type, percentage, amount, recurrent, extra))
                .when().post(COSTS)
                .then().statusCode(201).extract().path("id");
    }

    private void createContract() {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "netSalary": 5000, "grossSalary": 5000, "contractInitDate": "2026-01-01", "contractEndDate": null }
                        """)
                .when().post("/api/v2/contracts/employment/clt")
                .then().statusCode(201);
    }

    private void createIncome(String referenceDate, int amount) {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário", "referenceDate": "%s", "contractType": "CLT", "amount": %d }
                        """.formatted(referenceDate, amount))
                .when().post("/api/v2/incomes")
                .then().statusCode(201);
    }

    private static Matcher<Object> money(double expected) {
        return new FeatureMatcher<>(closeTo(expected, 0.001), "monetary value", "value") {
            @Override
            protected Double featureValueOf(Object actual) {
                return ((Number) actual).doubleValue();
            }
        };
    }
}
