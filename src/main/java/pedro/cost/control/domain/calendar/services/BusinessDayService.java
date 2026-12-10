package pedro.cost.control.domain.calendar.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.domain.calendar.dtos.BusinessDaysOutputDTO;
import pedro.cost.control.domain.calendar.dtos.HolidayOutputDTO;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BusinessDayService {

    private final SaoPauloHolidayCalendar holidayCalendar;

    /**
     * Dias úteis do mês anterior à data da renda: uma renda PJ recebida em dezembro
     * paga os dias trabalhados em novembro.
     */
    public int businessDaysWorkedBefore(LocalDate incomeReferenceDate) {
        return countBusinessDays(workedMonthOf(incomeReferenceDate));
    }

    public BusinessDaysOutputDTO getBusinessDaysWorkedBefore(LocalDate incomeReferenceDate) {
        return getBusinessDays(workedMonthOf(incomeReferenceDate));
    }

    public BusinessDaysOutputDTO getBusinessDays(YearMonth yearMonth) {
        List<HolidayOutputDTO> holidays = holidayCalendar.holidaysOf(yearMonth.getYear()).entrySet().stream()
                .filter(entry -> YearMonth.from(entry.getKey()).equals(yearMonth))
                .map(entry -> new HolidayOutputDTO(entry.getKey(), entry.getValue(), isWeekday(entry.getKey())))
                .toList();

        return new BusinessDaysOutputDTO(
                yearMonth.getYear(),
                yearMonth.getMonthValue(),
                countBusinessDays(yearMonth),
                holidays
        );
    }

    public int countBusinessDays(YearMonth yearMonth) {
        List<LocalDate> holidays = holidayCalendar.holidayDatesOf(yearMonth.getYear());
        int count = 0;

        for (int day = 1; day <= yearMonth.lengthOfMonth(); day++) {
            LocalDate date = yearMonth.atDay(day);

            if (isWeekday(date) && !holidays.contains(date)) {
                count++;
            }
        }

        return count;
    }

    private static YearMonth workedMonthOf(LocalDate incomeReferenceDate) {
        return YearMonth.from(incomeReferenceDate).minusMonths(1);
    }

    private static boolean isWeekday(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek != DayOfWeek.SATURDAY && dayOfWeek != DayOfWeek.SUNDAY;
    }
}
