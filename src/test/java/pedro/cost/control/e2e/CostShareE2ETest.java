package pedro.cost.control.e2e;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.hamcrest.FeatureMatcher;
import org.hamcrest.Matcher;
import pedro.cost.control.builders.dto.TestUser;
import pedro.cost.control.domain.balance.repositories.MonthlyBalanceRepository;
import pedro.cost.control.domain.contract.repositories.EmploymentContractCltRepository;
import pedro.cost.control.domain.contract.repositories.EmploymentContractPjRepository;
import pedro.cost.control.domain.contract.repositories.EmploymentContractRepository;
import pedro.cost.control.domain.contract.repositories.PjMonthlyWorkRepository;
import pedro.cost.control.domain.cost.repositories.CostDescriptionRepository;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.repositories.CostSharePersonRepository;
import pedro.cost.control.domain.cost.share.repositories.CostShareRepository;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.helpers.BaseE2ETest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.equalTo;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CostShareE2ETest extends BaseE2ETest {

    private static final String COSTS = "/api/v2/cost";
    private static final String PEOPLE = "/api/v2/cost-share-person";
    private static final String SHARES = "/api/v2/cost-share";
    private static final String BALANCE = "/api/v2/financial-balance/month";

    @Autowired private CostRepository costRepository;
    @Autowired private CostShareRepository costShareRepository;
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
        user = authHelper.createUser("shareUser", "shareuser@test.com");
        otherUser = authHelper.createUser("shareOtherUser", "shareotheruser@test.com");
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
    void costWithSharesShouldSplitTotalBetweenUserAndOtherPeople() {
        createCltContractAndIncome();

        Integer mariaId = authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"Maria\" }")
                .when().post(PEOPLE)
                .then().statusCode(201).extract().path("id");

        Integer costId = authenticatedRequest(user).contentType("application/json")
                .body(costBody(1000, """
                        "shares": [
                          { "personId": %d, "amount": 300 },
                          { "personName": "  joão  ", "amount": 200.50 }
                        ]
                        """.formatted(mariaId)))
                .when().post(COSTS)
                .then().statusCode(201)
                .body("amount", money(1000.0))
                .body("sharedAmount", money(500.5))
                .body("ownAmount", money(499.5))
                .body("shares.size()", equalTo(2))
                .body("moneySummary.expense", money(1000.0))
                .body("moneySummary.ownExpense", money(499.5))
                .body("moneySummary.receivable", money(500.5))
                .body("moneySummary.receivablePending", money(500.5))
                .extract().path("id");

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(COSTS)
                .then().statusCode(200)
                .body("[0].sharedAmount", money(500.5))
                .body("[0].ownAmount", money(499.5))
                .body("[0].shares.size()", equalTo(2));

        authenticatedRequest(user).when().get(PEOPLE)
                .then().statusCode(200)
                .body("size()", equalTo(2));

        Integer mariaShareId = authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(SHARES + "/receivables")
                .then().statusCode(200)
                .body("totalPaid", money(1000.0))
                .body("ownAmount", money(499.5))
                .body("totalShared", money(500.5))
                .body("totalPending", money(500.5))
                .body("people.size()", equalTo(2))
                .body("people[0].personName", equalTo("Maria"))
                .body("people[0].items[0].costId", equalTo(costId))
                .extract().path("people[0].items[0].shareId");

        authenticatedRequest(user).queryParam("id", mariaShareId).queryParam("reimbursed", true)
                .when().patch(SHARES + "/reimbursed")
                .then().statusCode(200).body("reimbursed", equalTo(true));

        authenticatedRequest(otherUser).queryParam("id", mariaShareId).queryParam("reimbursed", false)
                .when().patch(SHARES + "/reimbursed")
                .then().statusCode(404);

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(SHARES + "/receivables")
                .then().statusCode(200)
                .body("totalReimbursed", money(300.0))
                .body("totalPending", money(200.5));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(BALANCE)
                .then().statusCode(200)
                .body("moneySummary.income", money(5000.0))
                .body("moneySummary.balance", money(4000.0))
                .body("moneySummary.projectedBalance", money(4500.5))
                .body("moneySummary.receivablePending", money(200.5));
    }

    @Test
    void updatingCostShouldReplaceKeepOrRemoveShares() {
        createCltContractAndIncome();

        Integer costId = authenticatedRequest(user).contentType("application/json")
                .body(costBody(1000, "\"shares\": [ { \"personName\": \"Maria\", \"amount\": 300, \"reimbursed\": true } ]"))
                .when().post(COSTS)
                .then().statusCode(201).extract().path("id");

        // sem "shares": mantém as divisões existentes
        authenticatedRequest(user).contentType("application/json").queryParam("id", costId)
                .body(updateBody(800, ""))
                .when().put(COSTS)
                .then().statusCode(200)
                .body("sharedAmount", money(300.0))
                .body("ownAmount", money(500.0));

        // atualiza a parte da Maria (mantendo o reembolso) e adiciona o João
        authenticatedRequest(user).contentType("application/json").queryParam("id", costId)
                .body(updateBody(800, "\"shares\": [ { \"personName\": \"maria\", \"amount\": 400 }, { \"personName\": \"João\", \"amount\": 100 } ]"))
                .when().put(COSTS)
                .then().statusCode(200)
                .body("sharedAmount", money(500.0))
                .body("shares.find { it.personName == 'Maria' }.reimbursed", equalTo(true))
                .body("shares.find { it.personName == 'João' }.reimbursed", equalTo(false));

        // reduzir o total abaixo da soma das partes é inválido
        authenticatedRequest(user).contentType("application/json").queryParam("id", costId)
                .body(updateBody(100, ""))
                .when().put(COSTS)
                .then().statusCode(400);

        // lista vazia remove todas
        authenticatedRequest(user).contentType("application/json").queryParam("id", costId)
                .body(updateBody(800, "\"shares\": []"))
                .when().put(COSTS)
                .then().statusCode(200)
                .body("sharedAmount", money(0))
                .body("ownAmount", money(800.0));

        assertThat(costShareRepository.count()).isZero();
    }

    @Test
    void invalidSharesShouldBeRejected() {
        createCltContractAndIncome();

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(100, "\"shares\": [ { \"personName\": \"Maria\", \"amount\": 150 } ]"))
                .when().post(COSTS)
                .then().statusCode(400);

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(100, "\"shares\": [ { \"personName\": \"Maria\", \"amount\": 10 }, { \"personName\": \"MARIA\", \"amount\": 10 } ]"))
                .when().post(COSTS)
                .then().statusCode(400);

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(100, "\"shares\": [ { \"amount\": 10 } ]"))
                .when().post(COSTS)
                .then().statusCode(400);

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(100, "\"shares\": [ { \"personName\": \"Maria\", \"amount\": 0 } ]"))
                .when().post(COSTS)
                .then().statusCode(400);

        assertThat(costRepository.count()).isZero();
    }

    @Test
    void deletingCostShouldRemoveSharesAndPersonInUseCannotBeDeleted() {
        createCltContractAndIncome();

        Integer costId = authenticatedRequest(user).contentType("application/json")
                .body(costBody(100, "\"shares\": [ { \"personName\": \"Maria\", \"amount\": 40 } ]"))
                .when().post(COSTS)
                .then().statusCode(201).extract().path("id");

        Integer personId = authenticatedRequest(user).when().get(PEOPLE)
                .then().statusCode(200).extract().path("[0].id");

        authenticatedRequest(user).queryParam("id", personId).when().delete(PEOPLE).then().statusCode(409);

        authenticatedRequest(user).queryParam("id", costId).when().delete(COSTS).then().statusCode(200);

        assertThat(costShareRepository.count()).isZero();

        authenticatedRequest(user).queryParam("id", personId).when().delete(PEOPLE).then().statusCode(204);
    }

    @Test
    void analyticsShouldConsiderOnlyUserOwnAmount() {
        createCltContractAndIncome();

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(1000, "\"shares\": [ { \"personName\": \"Maria\", \"amount\": 400 } ]"))
                .when().post(COSTS)
                .then().statusCode(201);

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Aluguel", "referenceMonth": 1, "referenceYear": 2026, "calculationType": "FIXED",
                          "percentage": 0, "amount": 200, "recurrent": false, "paid": true }
                        """)
                .when().post(COSTS)
                .then().statusCode(201);

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get("/api/v2/cost-analytics/by-category")
                .then().statusCode(200)
                .body("totalCost", money(800))
                .body("totalPaid", money(200))
                .body("totalPending", money(600))
                .body("incomeCommitmentPercentage", money(16))
                .body("categories.find { it.name == 'Cartão de crédito' }.total", money(600))
                .body("categories.find { it.name == 'Aluguel' }.total", money(200));

        authenticatedRequest(user)
                .queryParam("startYear", 2026).queryParam("startMonth", 1)
                .queryParam("endYear", 2026).queryParam("endMonth", 1)
                .when().get("/api/v2/cost-analytics/evolution")
                .then().statusCode(200)
                .body("months[0].totalCost", money(800));
    }

    @Test
    void importingRecurrentCostShouldCopySharesAsNotReimbursed() {
        createCltContractAndIncome();

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Fatura cartão", "referenceMonth": 1, "referenceYear": 2026, "calculationType": "FIXED",
                          "percentage": 0, "amount": 500, "recurrent": true, "paid": false,
                          "shares": [ { "personName": "Maria", "amount": 200, "reimbursed": true } ] }
                        """)
                .when().post(COSTS)
                .then().statusCode(201);

        createIncome("2026-02-05");

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "sourceReferenceYear": 2026, "sourceReferenceMonth": 1, "targetReferenceYear": 2026, "targetReferenceMonth": 2 }
                        """)
                .when().post(COSTS + "/import-recurrent")
                .then().statusCode(201);

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 2)
                .when().get(COSTS)
                .then().statusCode(200)
                .body("[0].sharedAmount", money(200.0))
                .body("[0].pendingReimbursement", money(200.0))
                .body("[0].shares[0].reimbursed", equalTo(false));
    }

    /** Compara valores monetários ignorando a escala com que o JSON os representa (500, 500.0, 500.00). */
    private static Matcher<Object> money(double expected) {
        return new FeatureMatcher<>(closeTo(expected, 0.001), "monetary value", "value") {
            @Override
            protected Double featureValueOf(Object actual) {
                return ((Number) actual).doubleValue();
            }
        };
    }

    private void createIncome(String referenceDate) {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário", "referenceDate": "%s", "contractType": "CLT", "amount": 5000 }
                        """.formatted(referenceDate))
                .when().post("/api/v2/incomes")
                .then().statusCode(201);
    }

    private void createCltContractAndIncome() {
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
    }

    private static String costBody(int amount, String sharesField) {
        String suffix = sharesField.isBlank() ? "" : ", " + sharesField;
        return """
                { "description": "Cartão de crédito", "referenceMonth": 1, "referenceYear": 2026, "calculationType": "FIXED",
                  "percentage": 0, "amount": %d, "recurrent": false, "paid": false %s }
                """.formatted(amount, suffix);
    }

    private static String updateBody(int amount, String sharesField) {
        String suffix = sharesField.isBlank() ? "" : ", " + sharesField;
        return """
                { "description": "Cartão de crédito", "calculationType": "FIXED",
                  "percentage": 0, "amount": %d, "recurrent": false, "paid": false %s }
                """.formatted(amount, suffix);
    }
}
