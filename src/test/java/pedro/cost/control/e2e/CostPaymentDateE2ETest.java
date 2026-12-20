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

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CostPaymentDateE2ETest extends BaseE2ETest {

    private static final String COSTS = "/api/v2/cost";
    private static final String BALANCE = "/api/v2/financial-balance/month";
    private static final String BY_PAYMENT = "/api/v2/cost/by-payment";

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

    @BeforeAll
    void createUsers() {
        user = authHelper.createUser("paymentDateUser", "paymentdateuser@test.com");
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
    void registrationViewShouldKeepCostsInTheMonthTheyWereRegistered() {
        createCltContractAndIncomes();

        authenticatedRequest(user).contentType("application/json")
                .body(costBody("Aluguel", 1, 1000, "\"2026-02-10\"", false))
                .when().post(COSTS)
                .then().statusCode(201)
                .body("paymentDate", equalTo("2026-02-10"))
                .body("moneySummary.expense", money(1000.0));

        authenticatedRequest(user).contentType("application/json")
                .body(costBody("Mercado", 1, 200, "null", false))
                .when().post(COSTS)
                .then().statusCode(201);

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(COSTS)
                .then().statusCode(200)
                .body("description", containsInAnyOrder("Aluguel", "Mercado"));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(BALANCE)
                .then().statusCode(200)
                .body("moneySummary.expense", money(1200.0));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 2)
                .when().get(BALANCE)
                .then().statusCode(200)
                .body("moneySummary.expense", money(0.0));
    }

    @Test
    void paymentViewShouldGroupCostsByPaymentMonthFallingBackToRegistrationMonth() {
        createCltContractAndIncomes();

        authenticatedRequest(user).contentType("application/json")
                .body(costBody("Aluguel", 1, 1000, "\"2026-02-10\"", false))
                .when().post(COSTS).then().statusCode(201);
        authenticatedRequest(user).contentType("application/json")
                .body(costBody("Mercado", 1, 200, "null", false))
                .when().post(COSTS).then().statusCode(201);
        authenticatedRequest(user).contentType("application/json")
                .body(costBody("Internet", 2, 100, "\"2026-02-05\"", false))
                .when().post(COSTS).then().statusCode(201);

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(BY_PAYMENT)
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].description", equalTo("Mercado"))
                .body("[0].paymentDate", nullValue());

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 2)
                .when().get(BY_PAYMENT)
                .then().statusCode(200)
                .body("description", containsInAnyOrder("Aluguel", "Internet"))
                .body("find { it.description == 'Aluguel' }.referenceMonth", equalTo(1))
                .body("find { it.description == 'Aluguel' }.referenceYear", equalTo(2026));
    }

    @Test
    void updateShouldChangeAndClearPaymentDate() {
        createCltContractAndIncomes();

        Integer id = authenticatedRequest(user).contentType("application/json")
                .body(costBody("Aluguel", 1, 1000, "null", false))
                .when().post(COSTS).then().statusCode(201)
                .extract().path("id");

        authenticatedRequest(user).contentType("application/json").queryParam("id", id)
                .body("""
                        { "description": "Aluguel", "calculationType": "FIXED", "percentage": 0, "amount": 1000,
                          "recurrent": false, "paid": false, "paymentDate": "2026-03-01" }
                        """)
                .when().put(COSTS)
                .then().statusCode(200)
                .body("paymentDate", equalTo("2026-03-01"))
                .body("moneySummary.expense", money(1000.0));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 3)
                .when().get(BY_PAYMENT)
                .then().statusCode(200)
                .body("description", containsInAnyOrder("Aluguel"));

        authenticatedRequest(user).contentType("application/json").queryParam("id", id)
                .body("""
                        { "description": "Aluguel", "calculationType": "FIXED", "percentage": 0, "amount": 1000,
                          "recurrent": false, "paid": false, "paymentDate": null }
                        """)
                .when().put(COSTS)
                .then().statusCode(200)
                .body("paymentDate", nullValue());

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(BY_PAYMENT)
                .then().statusCode(200)
                .body("description", containsInAnyOrder("Aluguel"));
    }

    @Test
    void importRecurrentShouldShiftPaymentDateByTheSameNumberOfMonths() {
        createCltContractAndIncomes();

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Aluguel", "referenceMonth": 1, "referenceYear": 2026, "calculationType": "FIXED",
                          "percentage": 0, "amount": 1000, "recurrent": true, "paid": true, "paymentDate": "2026-02-10" }
                        """)
                .when().post(COSTS).then().statusCode(201);

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "sourceReferenceYear": 2026, "sourceReferenceMonth": 1, "targetReferenceYear": 2026, "targetReferenceMonth": 3 }
                        """)
                .when().post(COSTS + "/import-recurrent")
                .then().statusCode(201);

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 3)
                .when().get(COSTS)
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].paymentDate", equalTo("2026-04-10"));
    }

    private void createCltContractAndIncomes() {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "netSalary": 5000, "grossSalary": 5000, "contractInitDate": "2026-01-01", "contractEndDate": null }
                        """)
                .when().post("/api/v2/contracts/employment/clt")
                .then().statusCode(201);

        for (int month = 1; month <= 3; month++) {
            authenticatedRequest(user).contentType("application/json")
                    .body("""
                            { "description": "Salário", "referenceDate": "2026-%02d-05", "contractType": "CLT", "amount": 5000 }
                            """.formatted(month))
                    .when().post("/api/v2/incomes")
                    .then().statusCode(201);
        }
    }

    private static String costBody(String description, int month, int amount, String paymentDate, boolean paid) {
        return """
                { "description": "%s", "referenceMonth": %d, "referenceYear": 2026, "calculationType": "FIXED",
                  "percentage": 0, "amount": %d, "recurrent": false, "paid": %b, "paymentDate": %s }
                """.formatted(description, month, amount, paid, paymentDate);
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
