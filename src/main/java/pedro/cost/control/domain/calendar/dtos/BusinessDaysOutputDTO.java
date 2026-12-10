package pedro.cost.control.domain.calendar.dtos;

import java.util.List;

public record BusinessDaysOutputDTO(int year, int month, int businessDays, List<HolidayOutputDTO> holidays) {
}
