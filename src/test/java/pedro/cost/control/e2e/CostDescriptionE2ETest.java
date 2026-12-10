package pedro.cost.control.e2e;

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
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.helpers.BaseE2ETest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CostDescriptionE2ETest extends BaseE2ETest {

    private static final String DESCRIPTIONS = "/api/v2/cost-description";
    private static final String COSTS = "/api/v2/cost";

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

    @BeforeAll
    void createUsers() {
        user = authHelper.createUser("descUser", "descuser@test.com");
        otherUser = authHelper.createUser("descOtherUser", "descotheruser@test.com");
    }

    @BeforeEach
    @AfterEach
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
    void creatingEquivalentDescriptionShouldReturnExistingOne() {
        Integer id = authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"  Mercado   do mês \" }")
                .when().post(DESCRIPTIONS)
                .then().statusCode(201).body("name", equalTo("Mercado do mês"))
                .extract().path("id");

        authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"MERCADO DO MÊS\" }")
                .when().post(DESCRIPTIONS)
                .then().statusCode(200).body("id", equalTo(id));

        authenticatedRequest(otherUser).when().get(DESCRIPTIONS)
                .then().statusCode(200).body("size()", equalTo(0));
    }

    @Test
    void costShouldUseExistingDescriptionByIdOrCreateNewByName() {
        createCltContractAndIncome();

        Integer mercadoId = authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"Mercado\" }")
                .when().post(DESCRIPTIONS)
                .then().statusCode(201).extract().path("id");

        authenticatedRequest(user).contentType("application/json")
                .body(costBody("\"costDescriptionId\": " + mercadoId))
                .when().post(COSTS)
                .then().statusCode(201)
                .body("description", equalTo("Mercado"))
                .body("costDescriptionId", equalTo(mercadoId));

        Integer aluguelId = authenticatedRequest(user).contentType("application/json")
                .body(costBody("\"description\": \"Aluguel\""))
                .when().post(COSTS)
                .then().statusCode(201)
                .body("description", equalTo("Aluguel"))
                .extract().path("costDescriptionId");

        assertThat(aluguelId).isNotNull();

        authenticatedRequest(user).when().get(DESCRIPTIONS)
                .then().statusCode(200)
                .body("size()", equalTo(2));

        authenticatedRequest(user).queryParam("search", "merc").when().get(DESCRIPTIONS)
                .then().statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].usageCount", equalTo(1));

        authenticatedRequest(user).contentType("application/json")
                .body(costBody(""))
                .when().post(COSTS)
                .then().statusCode(400);

        authenticatedRequest(otherUser).contentType("application/json")
                .body(costBody("\"costDescriptionId\": " + mercadoId))
                .when().post(COSTS)
                .then().statusCode(404);
    }

    @Test
    void renamingShouldPropagateToCostsAndDeletingInUseShouldConflict() {
        createCltContractAndIncome();

        Integer id = authenticatedRequest(user).contentType("application/json")
                .body(costBody("\"description\": \"Luz\""))
                .when().post(COSTS)
                .then().statusCode(201).extract().path("costDescriptionId");

        authenticatedRequest(user).contentType("application/json")
                .body("{ \"name\": \"Energia elétrica\" }")
                .queryParam("id", id)
                .when().put(DESCRIPTIONS)
                .then().statusCode(200).body("name", equalTo("Energia elétrica"));

        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get(COSTS)
                .then().statusCode(200).body("[0].description", equalTo("Energia elétrica"));

        authenticatedRequest(user).queryParam("id", id).when().delete(DESCRIPTIONS).then().statusCode(409);

        costRepository.deleteAll();

        authenticatedRequest(user).queryParam("id", id).when().delete(DESCRIPTIONS).then().statusCode(204);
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

    private static String costBody(String descriptionField) {
        String prefix = descriptionField.isBlank() ? "" : descriptionField + ",";
        return """
                { %s "referenceMonth": 1, "referenceYear": 2026, "calculationType": "FIXED",
                  "percentage": 0, "amount": 100, "recurrent": false, "paid": false }
                """.formatted(prefix);
    }
}
