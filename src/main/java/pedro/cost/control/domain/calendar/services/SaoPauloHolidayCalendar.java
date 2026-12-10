package pedro.cost.control.domain.calendar.services;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Feriados que dão folga na cidade de São Paulo (nacionais, estadual e municipais),
 * as mesmas regras exibidas em feriados.com.br/SP/São Paulo.
 * Pontos facultativos (Carnaval, Quarta de Cinzas, Dia do Servidor...) não entram.
 */
@Component
public class SaoPauloHolidayCalendar {

    private static final Map<MonthDay, String> FIXED_HOLIDAYS = Map.ofEntries(
            Map.entry(MonthDay.of(1, 1), "Ano Novo"),
            Map.entry(MonthDay.of(1, 25), "Aniversário da Cidade de São Paulo"),
            Map.entry(MonthDay.of(4, 21), "Tiradentes"),
            Map.entry(MonthDay.of(5, 1), "Dia do Trabalho"),
            Map.entry(MonthDay.of(7, 9), "Revolução Constitucionalista"),
            Map.entry(MonthDay.of(9, 7), "Independência do Brasil"),
            Map.entry(MonthDay.of(10, 12), "Nossa Senhora Aparecida"),
            Map.entry(MonthDay.of(11, 2), "Finados"),
            Map.entry(MonthDay.of(11, 15), "Proclamação da República"),
            Map.entry(MonthDay.of(11, 20), "Consciência Negra"),
            Map.entry(MonthDay.of(12, 25), "Natal")
    );

    /** Feriados do ano ordenados por data, sem datas repetidas. */
    public Map<LocalDate, String> holidaysOf(int year) {
        Map<LocalDate, String> holidays = new TreeMap<>();

        FIXED_HOLIDAYS.forEach((monthDay, name) -> holidays.put(monthDay.atYear(year), name));

        LocalDate easter = easterSunday(year);
        holidays.put(easter.minusDays(2), "Sexta-feira Santa");
        holidays.put(easter.plusDays(60), "Corpus Christi");

        return holidays;
    }

    public List<LocalDate> holidayDatesOf(int year) {
        return List.copyOf(holidaysOf(year).keySet());
    }

    /** Domingo de Páscoa pelo algoritmo de Meeus/Jones/Butcher (calendário gregoriano). */
    static LocalDate easterSunday(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = ((h + l - 7 * m + 114) % 31) + 1;

        return LocalDate.of(year, month, day);
    }
}
