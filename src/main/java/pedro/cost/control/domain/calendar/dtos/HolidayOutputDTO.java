package pedro.cost.control.domain.calendar.dtos;

import java.time.LocalDate;

public record HolidayOutputDTO(LocalDate date, String name, boolean onBusinessDay) {
}
