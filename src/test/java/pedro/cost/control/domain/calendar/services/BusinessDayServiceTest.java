package pedro.cost.control.domain.calendar.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessDayServiceTest {

    private final SaoPauloHolidayCalendar calendar = new SaoPauloHolidayCalendar();
    private final BusinessDayService service = new BusinessDayService(calendar);

    @ParameterizedTest
    @CsvSource({"2024,2024-03-31", "2025,2025-04-20", "2026,2026-04-05", "2027,2027-03-28", "2030,2030-04-21"})
    void shouldComputeEasterSunday(int year, LocalDate expected) {
        assertThat(SaoPauloHolidayCalendar.easterSunday(year)).isEqualTo(expected);
    }

    @Test
    void shouldIncludeMovableHolidaysOfSaoPaulo2026() {
        assertThat(calendar.holidaysOf(2026))
                .containsEntry(LocalDate.of(2026, 4, 3), "Sexta-feira Santa")
                .containsEntry(LocalDate.of(2026, 6, 4), "Corpus Christi")
                .containsEntry(LocalDate.of(2026, 7, 9), "Revolução Constitucionalista")
                .doesNotContainKey(LocalDate.of(2026, 2, 16));
    }

    @ParameterizedTest
    @CsvSource({
            "2026,1,21",
            "2026,2,20",
            "2026,4,20",
            "2026,6,21",
            "2026,7,22",
            "2026,11,19",
            "2026,12,22"
    })
    void shouldCountBusinessDaysOfMonth(int year, int month, int expected) {
        assertThat(service.countBusinessDays(YearMonth.of(year, month))).isEqualTo(expected);
    }

    @Test
    void pjIncomeShouldUseBusinessDaysOfPreviousMonth() {
        assertThat(service.businessDaysWorkedBefore(LocalDate.of(2026, 12, 12))).isEqualTo(19);
        assertThat(service.businessDaysWorkedBefore(LocalDate.of(2027, 1, 10))).isEqualTo(22);
    }
}
