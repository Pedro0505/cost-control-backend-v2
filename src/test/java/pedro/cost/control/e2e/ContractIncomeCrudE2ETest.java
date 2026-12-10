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
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.income.repositories.IncomeRepository;
import pedro.cost.control.helpers.BaseE2ETest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ContractIncomeCrudE2ETest extends BaseE2ETest {

    private static final String CONTRACTS = "/api/v2/contracts";
    private static final String INCOMES = "/api/v2/incomes";

    @Autowired private CostRepository costRepository;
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
        user = authHelper.createUser("crudUser", "cruduser@test.com");
        otherUser = authHelper.createUser("crudOtherUser", "crudotheruser@test.com");
    }

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        costRepository.deleteAll();
        incomeRepository.deleteAll();
        pjMonthlyWorkRepository.deleteAll();
        monthlyBalanceRepository.deleteAll();
        employmentContractPjRepository.deleteAll();
        employmentContractCltRepository.deleteAll();
        employmentContractRepository.deleteAll();
    }

    @Test
    void shouldGetContractByIdOnlyForItsOwner() {
        Long id = createPjContract("50", "2026-01-01", null);

        authenticatedRequest(user).when().get(CONTRACTS + "/" + id)
                .then().statusCode(200)
                .body("contractType", equalTo("PJ"))
                .body("hourlyRate", equalTo(50.0f));

        authenticatedRequest(otherUser).when().get(CONTRACTS + "/" + id)
                .then().statusCode(404)
                .body("message", equalTo("Contrato não encontrado"));
    }

    @Test
    void updatingHourlyRateShouldRecalculateIncomesCostsAndBalance() {
        Long id = createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        createPercentageCost(1, "10");

        assertMonthSummary(1, "8000.00", "800.00", "7200.00");

        authenticatedRequest(user).contentType("application/json")
                .body(pjBody("52", "2026-01-01", null))
                .when().put(CONTRACTS + "/employment/pj/" + id)
                .then().statusCode(200)
                .body("hourlyRate", equalTo(52.0f));

        assertMonthSummary(1, "8320.00", "832.00", "7488.00");
    }

    @Test
    void updatingContractShouldKeepManualIncomeAmounts() {
        Long id = createCltContract("5000", "2026-01-01", null);
        createCltIncome("2026-01-05", "7000");

        authenticatedRequest(user).contentType("application/json")
                .body(cltBody("6000", "2026-01-01", null))
                .when().put(CONTRACTS + "/employment/clt/" + id)
                .then().statusCode(200);

        assertMonthSummary(1, "7000.00", "0", "7000.00");
    }

    @Test
    void updatingContractPeriodLeavingIncomesOutsideShouldReturn400() {
        Long id = createCltContract("5000", "2026-01-01", null);
        createCltIncome("2026-03-05", null);

        authenticatedRequest(user).contentType("application/json")
                .body(cltBody("5000", "2026-01-01", "2026-02-28"))
                .when().put(CONTRACTS + "/employment/clt/" + id)
                .then().statusCode(400)
                .body("message", equalTo("Existem rendas deste contrato fora do novo período"));
    }

    @Test
    void updatingContractWithWrongTypeEndpointShouldReturn400() {
        Long id = createCltContract("5000", "2026-01-01", null);

        authenticatedRequest(user).contentType("application/json")
                .body(pjBody("50", "2026-01-01", null))
                .when().put(CONTRACTS + "/employment/pj/" + id)
                .then().statusCode(400)
                .body("message", equalTo("O contrato informado não é do tipo PJ"));
    }

    @Test
    void deletingContractShouldHideItsIncomesAndCosts() {
        Long id = createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        createPercentageCost(1, "10");
        Long incomeId = incomeRepository.findAll().get(0).getId();

        deleteContract(id);

        assertThat(employmentContractRepository.findById(id)).isPresent();
        assertThat(incomeRepository.findAll()).hasSize(1);
        assertThat(costRepository.findAll()).hasSize(1);

        authenticatedRequest(user).queryParam("page", 0).queryParam("size", 10)
                .when().get(CONTRACTS).then().statusCode(200).body("totalElements", equalTo(0));
        authenticatedRequest(user).queryParam("page", 0).queryParam("size", 10)
                .when().get(INCOMES).then().statusCode(200).body("totalElements", equalTo(0));
        authenticatedRequest(user).when().get(INCOMES + "/" + incomeId).then().statusCode(404);
        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get("/api/v2/cost").then().statusCode(200).body("size()", equalTo(0));
        authenticatedRequest(user).queryParam("year", 2026).queryParam("month", 1)
                .when().get("/api/v2/financial-balance/month").then().statusCode(404);
        authenticatedRequest(user).when().get("/api/v2/monthly-balance/available-periods")
                .then().statusCode(200).body("size()", equalTo(0));
        authenticatedRequest(user).when().get(CONTRACTS + "/" + id).then().statusCode(404);
    }

    @Test
    void deletingContractWithoutDataShouldRemoveIt() {
        Long id = createCltContract("5000", "2026-01-01", null);

        deleteContract(id);

        assertThat(employmentContractRepository.findById(id)).isEmpty();
    }

    @Test
    void creatingContractOverDeletedPeriodWithoutActionShouldWarn() {
        Long id = createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        createPercentageCost(1, "10");
        deleteContract(id);

        authenticatedRequest(user).contentType("application/json")
                .body(pjBody("52", "2026-01-01", null))
                .when().post(CONTRACTS + "/employment/pj")
                .then().statusCode(409)
                .body("code", equalTo("DELETED_CONTRACT_DATA"))
                .body("deletedContracts[0].id", equalTo(id.intValue()))
                .body("deletedContracts[0].incomes", equalTo(1))
                .body("deletedContracts[0].costs", equalTo(1))
                .body("options", hasItems("REUSE", "DISCARD"));

        assertThat(employmentContractRepository.findAll()).hasSize(1);
    }

    @Test
    void reusingDeletedContractDataShouldRecalculateEverything() {
        Long oldId = createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        createPercentageCost(1, "10");
        deleteContract(oldId);

        authenticatedRequest(user).contentType("application/json")
                .body(pjBody("52", "2026-01-01", null))
                .queryParam("deletedDataAction", "REUSE")
                .when().post(CONTRACTS + "/employment/pj")
                .then().statusCode(201);

        assertThat(employmentContractRepository.findById(oldId)).isEmpty();
        assertMonthSummary(1, "8320.00", "832.00", "7488.00");
        authenticatedRequest(user).queryParam("page", 0).queryParam("size", 10)
                .when().get(INCOMES).then().statusCode(200)
                .body("totalElements", equalTo(1))
                .body("content[0].businessDays", equalTo(20));
    }

    @Test
    void discardingDeletedContractDataShouldRemoveIncomesAndCosts() {
        Long oldId = createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        createPercentageCost(1, "10");
        deleteContract(oldId);

        authenticatedRequest(user).contentType("application/json")
                .body(pjBody("52", "2026-01-01", null))
                .queryParam("deletedDataAction", "DISCARD")
                .when().post(CONTRACTS + "/employment/pj")
                .then().statusCode(201);

        assertThat(employmentContractRepository.findAll()).hasSize(1);
        assertThat(incomeRepository.findAll()).isEmpty();
        assertThat(costRepository.findAll()).isEmpty();
        assertThat(pjMonthlyWorkRepository.findAll()).isEmpty();

        createPjIncome("2026-01-10", 10, null);
        assertThat(incomeRepository.findAll()).singleElement()
                .satisfies(i -> assertThat(i.getAmount()).isEqualByComparingTo("4160.00"));
    }

    @Test
    void reusingDataFromDeletedContractOfAnotherTypeShouldReturn400() {
        Long oldId = createCltContract("5000", "2026-01-01", null);
        createCltIncome("2026-01-05", null);
        deleteContract(oldId);

        authenticatedRequest(user).contentType("application/json")
                .body(pjBody("52", "2026-01-01", null))
                .queryParam("deletedDataAction", "REUSE")
                .when().post(CONTRACTS + "/employment/pj")
                .then().statusCode(400)
                .body("message", equalTo("Só é possível reaproveitar os dados de um contrato excluído do mesmo tipo (PJ)"));
    }

    @Test
    void closingOpenContractThatHasLaterIncomesShouldReturn409() {
        createCltContract("5000", "2026-01-01", null);
        createCltIncome("2026-05-05", null);

        authenticatedRequest(user).contentType("application/json")
                .body(pjBody("50", "2026-04-01", null))
                .when().post(CONTRACTS + "/employment/pj")
                .then().statusCode(409);
    }

    @Test
    void getIncomeByIdShouldReturnIt() {
        createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        Long incomeId = incomeRepository.findAll().get(0).getId();

        authenticatedRequest(user).when().get(INCOMES + "/" + incomeId)
                .then().statusCode(200)
                .body("amount", equalTo(8000.0f))
                .body("businessDays", equalTo(20))
                .body("contractType", equalTo("PJ"));

        authenticatedRequest(otherUser).when().get(INCOMES + "/" + incomeId).then().statusCode(404);
    }

    @Test
    void updatingIncomeShouldRecalculateCostsAndBalance() {
        createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        createPercentageCost(1, "10");
        Long incomeId = incomeRepository.findAll().get(0).getId();

        updateIncome(incomeId, "2026-01-15", "9000", 20)
                .then().statusCode(200).body("amount", equalTo(9000.0f));
        assertMonthSummary(1, "9000.00", "900.00", "8100.00");

        updateIncome(incomeId, "2026-01-15", null, 21)
                .then().statusCode(200).body("amount", equalTo(8400.0f)).body("businessDays", equalTo(21));
        assertMonthSummary(1, "8400.00", "840.00", "7560.00");
    }

    @Test
    void updatingIncomeToAnotherMonthShouldReturn400() {
        createCltContract("5000", "2026-01-01", null);
        createCltIncome("2026-01-05", null);
        Long incomeId = incomeRepository.findAll().get(0).getId();

        updateIncome(incomeId, "2026-02-05", null, null)
                .then().statusCode(400)
                .body("message", equalTo("Para mudar o mês da renda, exclua-a e crie uma nova"));
    }

    @Test
    void updatingPjIncomeWithoutBusinessDaysShouldUsePreviousMonthBusinessDays() {
        createPjContract("50", "2026-01-01", null);
        createPjIncome("2026-01-10", 20, null);
        Long incomeId = incomeRepository.findAll().get(0).getId();

        // Dezembro/2025: 23 dias de semana - Natal = 22
        updateIncome(incomeId, "2026-01-10", null, null)
                .then().statusCode(200)
                .body("businessDays", equalTo(22))
                .body("amount", equalTo(8800.0f));
    }

    @Test
    void creatingPjIncomeWithoutBusinessDaysShouldUsePreviousMonthBusinessDays() {
        createPjContract("50", "2026-01-01", null);

        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário", "referenceDate": "2026-12-12", "contractType": "PJ" }
                        """)
                .when().post(INCOMES)
                .then().statusCode(201);

        // Novembro/2026: 21 dias de semana - Finados (seg) - Consciência Negra (sex) = 19
        authenticatedRequest(user).when().get(INCOMES + "?page=0&size=10")
                .then().statusCode(200)
                .body("content[0].businessDays", equalTo(19))
                .body("content[0].amount", equalTo(7600.0f));
    }

    @Test
    void businessDaysSuggestionShouldReturnPreviousMonth() {
        authenticatedRequest(user).when().get("/api/v2/business-days/pj-income-suggestion?referenceDate=2026-12-12")
                .then().statusCode(200)
                .body("year", equalTo(2026))
                .body("month", equalTo(11))
                .body("businessDays", equalTo(19))
                .body("holidays.date", hasItems("2026-11-02", "2026-11-15", "2026-11-20"));

        authenticatedRequest(user).when().get("/api/v2/business-days/2026/13").then().statusCode(400);
    }

    @Test
    void deletingIncomeByPathShouldWork() {
        createCltContract("5000", "2026-01-01", null);
        createCltIncome("2026-01-05", null);
        Long incomeId = incomeRepository.findAll().get(0).getId();

        authenticatedRequest(user).when().delete(INCOMES + "/" + incomeId).then().statusCode(204);

        assertThat(incomeRepository.findAll()).isEmpty();
    }

    private void assertMonthSummary(int month, String income, String expense, String balance) {
        JsonPath json = authenticatedRequest(user)
                .queryParam("year", 2026).queryParam("month", month)
                .when().get("/api/v2/financial-balance/month")
                .then().statusCode(200).extract().jsonPath();

        assertThat(new BigDecimal(json.getString("moneySummary.income"))).isEqualByComparingTo(income);
        assertThat(new BigDecimal(json.getString("moneySummary.expense"))).isEqualByComparingTo(expense);
        assertThat(new BigDecimal(json.getString("moneySummary.balance"))).isEqualByComparingTo(balance);
    }

    private io.restassured.response.Response updateIncome(Long id, String date, String amount, Integer businessDays) {
        return authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário editado", "referenceDate": "%s", "amount": %s, "businessDays": %s }
                        """.formatted(date, amount, businessDays))
                .when().put(INCOMES + "/" + id);
    }

    private void deleteContract(Long id) {
        authenticatedRequest(user).when().delete(CONTRACTS + "/" + id).then().statusCode(204);
    }

    private Long createPjContract(String hourlyRate, String init, String end) {
        authenticatedRequest(user).contentType("application/json")
                .body(pjBody(hourlyRate, init, end))
                .when().post(CONTRACTS + "/employment/pj")
                .then().statusCode(201);
        return latestActiveContractId();
    }

    private Long createCltContract(String netSalary, String init, String end) {
        authenticatedRequest(user).contentType("application/json")
                .body(cltBody(netSalary, init, end))
                .when().post(CONTRACTS + "/employment/clt")
                .then().statusCode(201);
        return latestActiveContractId();
    }

    private Long latestActiveContractId() {
        return employmentContractRepository.findAllActiveByUserId(user.user().getId()).stream()
                .map(c -> c.getId())
                .max(Long::compare)
                .orElseThrow();
    }

    private void createPjIncome(String date, int businessDays, String amount) {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário", "referenceDate": "%s", "contractType": "PJ",
                          "amount": %s, "businessDays": %d }
                        """.formatted(date, amount, businessDays))
                .when().post(INCOMES)
                .then().statusCode(201);
    }

    private void createCltIncome(String date, String amount) {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "description": "Salário", "referenceDate": "%s", "contractType": "CLT", "amount": %s }
                        """.formatted(date, amount))
                .when().post(INCOMES)
                .then().statusCode(201);
    }

    private void createPercentageCost(int month, String percentage) {
        authenticatedRequest(user).contentType("application/json")
                .body("""
                        { "referenceMonth": %d, "referenceYear": 2026, "description": "Investimento",
                          "calculationType": "PERCENTAGE", "percentage": %s, "amount": 0,
                          "recurrent": false, "paid": false }
                        """.formatted(month, percentage))
                .when().post("/api/v2/cost")
                .then().statusCode(201);
    }

    private static String pjBody(String hourlyRate, String init, String end) {
        return """
                { "hourlyRate": %s, "contractInitDate": "%s", "contractEndDate": %s }
                """.formatted(hourlyRate, init, end == null ? "null" : "\"" + end + "\"");
    }

    private static String cltBody(String netSalary, String init, String end) {
        return """
                { "netSalary": %s, "grossSalary": %s, "contractInitDate": "%s", "contractEndDate": %s }
                """.formatted(netSalary, netSalary, init, end == null ? "null" : "\"" + end + "\"");
    }
}
