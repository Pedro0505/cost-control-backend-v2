package pedro.cost.control.e2e;

import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.helpers.BaseE2ETest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CostCategoryAnalyticsE2ETest extends BaseE2ETest {

    private static final String ANALYTICS = "/api/v2/cost-analytics";

    @Autowired private CostRepository costRepository;
    @Autowired private CostDescriptionRepository costDescriptionRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private PjMonthlyWorkRepository pjMonthlyWorkRepository;
    @Autowired private MonthlyBalanceRepository monthlyBalanceRepository;
    @Autowired private EmploymentContractRepository employmentContractRepository;
    @Autowired private EmploymentContractPjRepository employmentContractPjRepository;
    @Autowired private EmploymentContractCltRepository employmentContractCltRepository;

    private TestUser user;
    private TestUser otherUser;
    private Integer mercadoId;

    /**
     * Jan/2026 (renda 5000): Aluguel 2000 (recorrente), Mercado 1000 (pago), Luz 500
     * Fev/2026 (renda 5000): Aluguel 2000 (recorrente), Mercado 1500, Internet 100
     */
    @BeforeAll
    void seed() {
        cleanDatabase();
        user = authHelper.createUser("analyticsUser", "analyticsuser@test.com");
        otherUser = authHelper.createUser("analyticsOther", "analyticsother@test.com");

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "netSalary": 5000, "grossSalary": 5000, "contractInitDate": "2026-01-01", "contractEndDate": null }
                        """)
                .when().post("/api/v2/contracts/employment/clt")
                .then().statusCode(201);

        createIncome("2026-01-05");
        createIncome("2026-02-05");

        createCost(1, "Aluguel", "2000", true, false);
        mercadoId = createCost(1, "Mercado", "1000", false, true);
        createCost(1, "Luz", "500", false, false);
        createCost(2, "Aluguel", "2000", true, false);
        createCost(2, "Mercado", "1500", false, false);
        createCost(2, "Internet", "100", false, false);
    }

    @AfterAll
    void cleanDatabase() {
        costRepository.deleteAll();
        costDescriptionRepository.deleteAll();
        incomeRepository.deleteAll();
        pjMonthlyWorkRepository.deleteAll();
        monthlyBalanceRepository.deleteAll();
        employmentContractPjRepository.deleteAll();
        employmentContractCltRepository.deleteAll();
        employmentContractRepository.deleteAll();
    }

    @Test
    void breakdownShouldGroupMonthCostsByCategory() {
        JsonPath json = authenticatedRequest(user)
                .queryParam("year", 2026).queryParam("month", 1)
                .when().get(ANALYTICS + "/by-category")
                .then().statusCode(200).extract().jsonPath();

        assertDecimal(json, "totalCost", "3500");
        assertDecimal(json, "totalIncome", "5000");
        assertDecimal(json, "totalPaid", "1000");
        assertDecimal(json, "totalPending", "2500");
        assertDecimal(json, "recurrentTotal", "2000");
        assertDecimal(json, "incomeCommitmentPercentage", "70.00");
        assertThat(json.getList("categories")).hasSize(3);
        assertThat(json.getString("categories[0].name")).isEqualTo("Aluguel");
        assertDecimal(json, "categories[0].shareOfCosts", "57.14");
        assertDecimal(json, "categories[0].shareOfIncome", "40.00");
        assertThat(json.getString("categories[1].name")).isEqualTo("Mercado");
        assertDecimal(json, "categories[1].paidAmount", "1000");
    }

    @Test
    void breakdownOfEmptyMonthShouldReturnZeros() {
        JsonPath json = authenticatedRequest(user)
                .queryParam("year", 2025).queryParam("month", 6)
                .when().get(ANALYTICS + "/by-category")
                .then().statusCode(200).extract().jsonPath();

        assertDecimal(json, "totalCost", "0");
        assertThat(json.getList("categories")).isEmpty();
        assertThat(json.getString("incomeCommitmentPercentage")).isNull();
    }

    @Test
    void evolutionShouldAlignSeriesWithMonthsAndGroupOthers() {
        JsonPath json = authenticatedRequest(user)
                .queryParam("startYear", 2026).queryParam("startMonth", 1)
                .queryParam("endYear", 2026).queryParam("endMonth", 3)
                .queryParam("top", 2)
                .when().get(ANALYTICS + "/evolution")
                .then().statusCode(200).extract().jsonPath();

        assertThat(json.getList("months")).hasSize(3);
        assertDecimal(json, "months[1].totalCost", "3600");
        assertDecimal(json, "months[1].incomeCommitmentPercentage", "72.00");
        assertDecimal(json, "months[2].totalCost", "0");

        assertThat(json.getList("series")).hasSize(3);
        assertThat(json.getString("series[0].name")).isEqualTo("Aluguel");
        assertThat(json.getString("series[1].name")).isEqualTo("Mercado");
        assertThat(json.getBoolean("series[2].others")).isTrue();
        assertDecimal(json, "series[2].values[0]", "500");
        assertDecimal(json, "series[2].values[1]", "100");
        assertDecimal(json, "series[2].values[2]", "0");
    }

    @Test
    void comparisonShouldDefaultToPreviousMonth() {
        JsonPath json = authenticatedRequest(user)
                .queryParam("year", 2026).queryParam("month", 2)
                .when().get(ANALYTICS + "/comparison")
                .then().statusCode(200).extract().jsonPath();

        assertThat(json.getInt("base.month")).isEqualTo(1);
        assertDecimal(json, "difference", "100");
        // Luz (-500) e Mercado (+500) empatam na diferença absoluta; desempate por nome
        assertThat(json.getString("categories[0].name")).isEqualTo("Luz");
        assertThat(json.getString("categories[1].name")).isEqualTo("Mercado");
        assertThat(json.getString("categories[1].status")).isEqualTo("INCREASED");
        assertDecimal(json, "categories[1].variationPercentage", "50.00");
        assertThat(json.getString("categories[3].name")).isEqualTo("Aluguel");
        assertThat(json.getString("categories.find { it.name == 'Luz' }.status")).isEqualTo("REMOVED");
        assertThat(json.getString("categories.find { it.name == 'Internet' }.status")).isEqualTo("NEW");
        assertThat(json.getString("categories.find { it.name == 'Aluguel' }.status")).isEqualTo("UNCHANGED");
    }

    @Test
    void categoryHistoryShouldSummarizeOneCategory() {
        JsonPath json = authenticatedRequest(user)
                .queryParam("startYear", 2026).queryParam("startMonth", 1)
                .queryParam("endYear", 2026).queryParam("endMonth", 3)
                .when().get(ANALYTICS + "/category/" + mercadoId + "/history")
                .then().statusCode(200).extract().jsonPath();

        assertThat(json.getString("name")).isEqualTo("Mercado");
        assertDecimal(json, "total", "2500");
        assertDecimal(json, "monthlyAverage", "1250.00");
        assertDecimal(json, "averageOverPeriod", "833.33");
        assertThat(json.getInt("monthsWithCost")).isEqualTo(2);
        assertThat(json.getInt("highestMonth.month")).isEqualTo(2);
        assertThat(json.getInt("lowestMonth.month")).isEqualTo(1);
        assertThat(json.getList("months")).hasSize(3);

        authenticatedRequest(otherUser)
                .when().get(ANALYTICS + "/category/" + mercadoId + "/history")
                .then().statusCode(404);
    }

    @Test
    void invalidParametersShouldReturnBadRequest() {
        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 13)
                .when().get(ANALYTICS + "/by-category").then().statusCode(400);
        authenticatedRequest(user).queryParam("startYear", 2026).queryParam("startMonth", 5)
                .queryParam("endYear", 2026).queryParam("endMonth", 1)
                .when().get(ANALYTICS + "/evolution").then().statusCode(400);
        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 2)
                .queryParam("baseYear", 2026).queryParam("baseMonth", 2)
                .when().get(ANALYTICS + "/comparison").then().statusCode(400);
    }

    private void createIncome(String date) {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário", "referenceDate": "%s", "contractType": "CLT", "amount": 5000 }
                        """.formatted(date))
                .when().post("/api/v2/incomes")
                .then().statusCode(201);
    }

    private Integer createCost(int month, String description, String amount, boolean recurrent, boolean paid) {
        return authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "referenceMonth": %d, "referenceYear": 2026, "description": "%s", "calculationType": "FIXED",
                          "percentage": 0, "amount": %s, "recurrent": %s, "paid": %s }
                        """.formatted(month, description, amount, recurrent, paid))
                .when().post("/api/v2/cost")
                .then().statusCode(201)
                .extract().path("costDescriptionId");
    }

    private static void assertDecimal(JsonPath json, String path, String expected) {
        assertThat(new BigDecimal(json.getString(path))).isEqualByComparingTo(expected);
    }
}
