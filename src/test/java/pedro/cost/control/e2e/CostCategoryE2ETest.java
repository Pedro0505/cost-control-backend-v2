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
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.helpers.BaseE2ETest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CostCategoryE2ETest extends BaseE2ETest {

    private static final String CATEGORIES = "/api/v2/cost-category";
    private static final String DESCRIPTIONS = "/api/v2/cost-description";
    private static final String COSTS = "/api/v2/cost";

    @Autowired private CostRepository costRepository;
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
        user = authHelper.createUser("categoryUser", "categoryuser@test.com");
        otherUser = authHelper.createUser("categoryOtherUser", "categoryotheruser@test.com");
    }

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        costRepository.deleteAll();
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
    void categoryChosenOnCostShouldApplyToEveryMonthWithSameDescription() {
        createCltContractAndIncome();

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(1, "\"description\": \"Mercado\""))
                .when().post(COSTS).then().statusCode(201)
                .body("costCategoryId", nullValue());

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(2, "\"description\": \"mercado\", \"applyCategory\": true, \"categoryName\": \"Alimentação\""))
                .when().post(COSTS).then().statusCode(201)
                .body("costCategoryName", equalTo("Alimentação"));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(COSTS).then().statusCode(200)
                .body("[0].costCategoryName", equalTo("Alimentação"));

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(3, "\"description\": \"Mercado\""))
                .when().post(COSTS).then().statusCode(201)
                .body("costCategoryName", equalTo("Alimentação"));

        authenticatedRequest(user).when().get(CATEGORIES).then().statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].descriptionCount", equalTo(1))
                .body("[0].costCount", equalTo(3));

        authenticatedRequest(otherUser).when().get(CATEGORIES).then().statusCode(200).body("size()", equalTo(0));
    }

    @Test
    void renameAndDeleteShouldReflectOnCosts() {
        createCltContractAndIncome();

        Integer categoryId = authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"  Casa \" }")
                .when().post(CATEGORIES).then().statusCode(201).body("name", equalTo("Casa"))
                .extract().path("id");

        authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"CASA\" }")
                .when().post(CATEGORIES).then().statusCode(200).body("id", equalTo(categoryId));

        Integer descriptionId = authenticatedRequest(user).contentType("application/json")
                .body(costBody(1, "\"description\": \"Luz\""))
                .when().post(COSTS).then().statusCode(201).extract().path("costDescriptionId");

        authenticatedRequest(user).contentType("application/json")
                .body("{ \"costCategoryId\": " + categoryId + " }")
                .queryParam("id", descriptionId)
                .when().put(DESCRIPTIONS + "/category").then().statusCode(200)
                .body("costCategoryName", equalTo("Casa"));

        authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"Moradia\" }")
                .queryParam("id", categoryId)
                .when().put(CATEGORIES).then().statusCode(200).body("name", equalTo("Moradia"));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(COSTS).then().statusCode(200)
                .body("[0].costCategoryName", equalTo("Moradia"));

        authenticatedRequest(user).queryParam("id", categoryId).when().delete(CATEGORIES).then().statusCode(204);

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(COSTS).then().statusCode(200)
                .body("[0].costCategoryId", nullValue());

        authenticatedRequest(user).when().get(DESCRIPTIONS).then().statusCode(200)
                .body("[0].costCategoryId", nullValue());
    }

    @Test
    void analyticsShouldGroupByCategoryAndMonth() {
        createCltContractAndIncome();

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(1, "\"description\": \"Mercado\", \"applyCategory\": true, \"categoryName\": \"Alimentação\""))
                .when().post(COSTS).then().statusCode(201);
        authenticatedRequest(user).contentType("application/json")
                .body(costBody(2, "\"description\": \"Padaria\", \"applyCategory\": true, \"categoryName\": \"alimentação\""))
                .when().post(COSTS).then().statusCode(201);
        authenticatedRequest(user).contentType("application/json")
                .body(costBody(2, "\"description\": \"Cinema\""))
                .when().post(COSTS).then().statusCode(201);

        JsonPath result = authenticatedRequest(user)
                .queryParam("startYear", 2026).queryParam("startMonth", 1)
                .queryParam("endYear", 2026).queryParam("endMonth", 3)
                .when().get(CATEGORIES + "/analytics")
                .then().statusCode(200)
                .extract().jsonPath();

        assertThat(result.getInt("monthCount")).isEqualTo(3);
        assertThat(result.getDouble("total")).isEqualTo(300.0);
        assertThat(result.getDouble("uncategorizedTotal")).isEqualTo(100.0);
        assertThat(result.getDouble("income")).isEqualTo(15000.0);

        List<Map<String, Object>> categories = result.getList("categories");
        assertThat(categories).hasSize(2);
        assertThat(categories.get(0).get("name")).isEqualTo("Alimentação");
        assertThat(((Number) categories.get(0).get("total")).doubleValue()).isEqualTo(200.0);
        assertThat(result.getList("categories[0].monthly", Float.class)).containsExactly(100f, 100f, 0f);
        assertThat(result.getList("categories[0].descriptions")).hasSize(2);
        assertThat(categories.get(1).get("uncategorized")).isEqualTo(true);
        assertThat(result.getDouble("highestMonth.total")).isEqualTo(200.0);

        authenticatedRequest(user)
                .queryParam("startYear", 2026).queryParam("startMonth", 5)
                .queryParam("endYear", 2026).queryParam("endMonth", 1)
                .when().get(CATEGORIES + "/analytics")
                .then().statusCode(400);
    }

    private void createCltContractAndIncome() {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "netSalary": 5000, "grossSalary": 5000, "contractInitDate": "2026-01-01", "contractEndDate": null }
                        """)
                .when().post("/api/v2/contracts/employment/clt")
                .then().statusCode(201);

        for (int month = 1; month <= 3; month++) {
            authenticatedRequest(user).contentType("application/json")
                    .body("""
                            { "description": "Salário", "referenceDate": "2026-0%d-05", "contractType": "CLT", "amount": 5000 }
                            """.formatted(month))
                    .when().post("/api/v2/incomes")
                    .then().statusCode(201);
        }
    }

    private static String costBody(int month, String fields) {
        return """
                { %s, "referenceMonth": %d, "referenceYear": 2026, "calculationType": "FIXED",
                  "percentage": 0, "amount": 100, "recurrent": false, "paid": false }
                """.formatted(fields, month);
    }
}
