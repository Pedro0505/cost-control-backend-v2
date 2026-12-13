package pedro.cost.control.e2e;

import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pedro.cost.control.builders.dto.TestUser;
import pedro.cost.control.helpers.BaseE2ETest;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonthWithoutIncomeE2ETest extends BaseE2ETest {

    private TestUser user;

    @BeforeEach
    void seed() {
        user = authHelper.createUser();
        post("/api/v2/contracts/employment/clt", Map.of("netSalary", 5000, "grossSalary", 5000, "contractInitDate", "2026-01-01")).statusCode(201);
        income("2026-01-05", 5000);
    }

    @Test
    void costsShouldStayVisibleAndEditableAfterTheIncomeIsDeleted() {
        int fixed = cost("Mercado", "FIXED", 100, 0, List.of());
        int percentage = cost("Dízimo", "PERCENTAGE", 0, 10, List.of(Map.of("personName", "Maria", "amount", 50)));

        authenticatedRequest(user).when().delete("/api/v2/incomes/" + incomeId()).then().statusCode(204);

        authenticatedRequest(user).when().get("/api/v2/monthly-balance/available-periods")
                .then().statusCode(200)
                .body("[0].availableYear", equalTo(2026));
        balance(1).statusCode(200)
                .body("moneySummary.income", equalTo(0))
                .body("costs.size()", equalTo(2));

        pay(fixed, "FIXED", 100, 0).statusCode(200).body("amount", equalTo(100));
        pay(percentage, "PERCENTAGE", 0, 10).statusCode(200).body("paid", equalTo(true));

        post("/api/v2/cost", costBody("Novo", "FIXED", 10, 0, List.of())).statusCode(404).body("message", containsString("01/2026"));
        balance(2).statusCode(404);
    }

    @Test
    void recurrentImportShouldSkipCostsWhoseSharesExceedTheNewAmount() {
        cost("Dízimo", "PERCENTAGE", 0, 10, List.of(Map.of("personName", "Maria", "amount", 300)));
        cost("Internet", "FIXED", 100, 0, List.of());
        income("2026-02-05", 1000);
        Map<String, Integer> period = Map.of("sourceReferenceYear", 2026, "sourceReferenceMonth", 1, "targetReferenceYear", 2026, "targetReferenceMonth", 2);

        authenticatedRequest(user).queryParams(period).when().get("/api/v2/cost/recurrent/origin-destination")
                .then().statusCode(200)
                .body("findAll { it.sharesExceedAmount }.description", hasItem("Dízimo"))
                .body("size()", equalTo(2));
        post("/api/v2/cost/import-recurrent", period).statusCode(201);

        balance(2).statusCode(200).body("costs.description", equalTo(List.of("Internet")));
    }

    private void income(String date, int amount) {
        post("/api/v2/incomes", Map.of("description", "Salário", "referenceDate", date, "contractType", "CLT", "amount", amount)).statusCode(201);
    }

    private int incomeId() {
        return authenticatedRequest(user).when().get("/api/v2/incomes?page=0&size=5").then().statusCode(200).extract().path("content[0].id");
    }

    private int cost(String description, String type, int amount, int percentage, List<?> shares) {
        return post("/api/v2/cost", costBody(description, type, amount, percentage, shares)).statusCode(201).extract().path("id");
    }

    private Map<String, Object> costBody(String description, String type, int amount, int percentage, List<?> shares) {
        return Map.of("description", description, "calculationType", type, "amount", amount, "percentage", percentage,
                "recurrent", true, "paid", false, "referenceYear", 2026, "referenceMonth", 1, "shares", shares);
    }

    private ValidatableResponse pay(int id, String type, int amount, int percentage) {
        return authenticatedRequest(user).contentType("application/json")
                .body(Map.of("description", "Pago", "calculationType", type, "amount", amount, "percentage", percentage, "recurrent", true, "paid", true))
                .when().put("/api/v2/cost?id=" + id).then();
    }

    private ValidatableResponse balance(int month) {
        return authenticatedRequest(user).queryParam("year", 2026).queryParam("month", month).when().get("/api/v2/financial-balance/month").then();
    }

    private ValidatableResponse post(String path, Object body) {
        return authenticatedRequest(user).contentType("application/json").body(body).when().post(path).then();
    }
}
