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
                .doesNotContainKey(LocalDate.of(2026, 2, 16)); // Carnaval é ponto facultativo
    }

    // Contagens conferidas com o calendário de feriados.com.br/SP/São Paulo/2026
    @ParameterizedTest
    @CsvSource({
            "2026,1,21",  // 22 dias de semana - Ano Novo (qui); Aniversário de SP cai no domingo
            "2026,2,20",  // Carnaval não conta como feriado
            "2026,4,20",  // 22 - Sexta-feira Santa - Tiradentes
            "2026,6,21",  // 22 - Corpus Christi
            "2026,7,22",  // 23 - Revolução Constitucionalista
            "2026,11,19", // 21 - Finados - Consciência Negra (Proclamação cai no domingo)
            "2026,12,22"  // 23 - Natal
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
