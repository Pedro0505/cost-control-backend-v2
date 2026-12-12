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

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MoneySummaryPaidE2ETest extends BaseE2ETest {

    private static final String COSTS = "/api/v2/cost";
    private static final String BALANCE = "/api/v2/financial-balance/month";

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
        user = authHelper.createUser("paidSummaryUser", "paidsummaryuser@test.com");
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
    void summaryShouldSplitExpenseBetweenPaidAndStillToPay() {
        createCltContractAndIncome();

        authenticatedRequest(user).contentType("application/json")
                .body(costBody("Aluguel", 300, true))
                .when().post(COSTS)
                .then().statusCode(201)
                .body("moneySummary.expense", money(300.0))
                .body("moneySummary.paidExpense", money(300.0))
                .body("moneySummary.unpaidExpense", money(0.0));

        Integer unpaidId = authenticatedRequest(user).contentType("application/json")
                .body(costBody("Mercado", 200, false))
                .when().post(COSTS)
                .then().statusCode(201)
                .extract().path("id");

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(BALANCE)
                .then().statusCode(200)
                .body("moneySummary.expense", money(500.0))
                .body("moneySummary.paidExpense", money(300.0))
                .body("moneySummary.unpaidExpense", money(200.0));

        authenticatedRequest(user).contentType("application/json").queryParam("id", unpaidId)
                .body("""
                        { "description": "Mercado", "calculationType": "FIXED", "percentage": 0, "amount": 200, "recurrent": false, "paid": true }
                        """)
                .when().put(COSTS)
                .then().statusCode(200)
                .body("moneySummary.paidExpense", money(500.0))
                .body("moneySummary.unpaidExpense", money(0.0));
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

    private static String costBody(String description, int amount, boolean paid) {
        return """
                { "description": "%s", "referenceMonth": 1, "referenceYear": 2026, "calculationType": "FIXED",
                  "percentage": 0, "amount": %d, "recurrent": false, "paid": %b }
                """.formatted(description, amount, paid);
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
