package pedro.cost.control.utils;

import org.junit.jupiter.api.Test;
import pedro.cost.control.config.exceptions.BadRequestException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MonthYearUtilsTest {

    private final int currentYear = LocalDate.now().getYear();

    @Test
    void shouldAcceptInvoiceFromNextYear() {
        assertDoesNotThrow(() -> MonthYearUtils.validateMonthAndYear(currentYear + 1, 1));
    }

    @Test
    void shouldRejectYearsOutOfRange() {
        assertThrows(BadRequestException.class, () -> MonthYearUtils.validateMonthAndYear(currentYear + 2, 1));
        assertThrows(BadRequestException.class, () -> MonthYearUtils.validateMonthAndYear(1999, 12));
    }
}
