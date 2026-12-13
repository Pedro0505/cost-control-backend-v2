package pedro.cost.control.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import pedro.cost.control.domain.calendar.services.BusinessDayService;
import pedro.cost.control.domain.calendar.services.SaoPauloHolidayCalendar;
import pedro.cost.control.domain.cost.services.CostCloneService;
import pedro.cost.control.domain.salary.context.SalaryCalculationContext;
import pedro.cost.control.domain.salary.strategy.PjSalaryCalculationStrategy;
import pedro.cost.control.utils.TextNormalizer;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class CalculationCasesTest {

    private final JsonNode cases = load();

    @Test
    void percentageShouldMatchSharedCases() {
        cases.get("percentage").forEach(item -> assertThat(MonetaryCalculationRules.applyPercentage(decimal(item, "income"), decimal(item, "percentage")))
                .as(item.toString())
                .isEqualByComparingTo(decimal(item, "expected")));
    }

    @Test
    void pjSalaryShouldMatchSharedCases() {
        PjSalaryCalculationStrategy strategy = new PjSalaryCalculationStrategy();
        cases.get("pjSalary").forEach(item -> assertThat(strategy.calculate(new SalaryCalculationContext(null, decimal(item, "hourlyRate"), item.get("businessDays").asInt(), 8)))
                .as(item.toString())
                .isEqualByComparingTo(decimal(item, "expected")));
    }

    @Test
    void namesShouldMatchSharedCases() {
        cases.get("duplicityKey").forEach(item -> assertThat(
                CostCloneService.normalizeDescription(item.get("first").asText()).equals(CostCloneService.normalizeDescription(item.get("second").asText())))
                .as(item.toString())
                .isEqualTo(item.get("equal").asBoolean()));
        cases.get("nameKey").forEach(item -> assertThat(
                TextNormalizer.key(item.get("first").asText()).equals(TextNormalizer.key(item.get("second").asText())))
                .as(item.toString())
                .isEqualTo(item.get("equal").asBoolean()));
    }

    @Test
    void businessDaysShouldMatchSharedCases() {
        BusinessDayService service = new BusinessDayService(new SaoPauloHolidayCalendar());
        cases.get("businessDays").forEach(item -> assertThat(service.countBusinessDays(YearMonth.of(item.get("year").asInt(), item.get("month").asInt())))
                .as(item.toString())
                .isEqualTo(item.get("expected").asInt()));
    }

    private static BigDecimal decimal(JsonNode node, String field) {
        return new BigDecimal(node.get(field).asText());
    }

    private static JsonNode load() {
        try (InputStream input = CalculationCasesTest.class.getResourceAsStream("/calculation-cases.json")) {
            return new ObjectMapper().readTree(input);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
