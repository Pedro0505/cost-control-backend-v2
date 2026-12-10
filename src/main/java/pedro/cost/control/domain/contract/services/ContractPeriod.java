package pedro.cost.control.domain.contract.services;

import pedro.cost.control.domain.contract.entities.EmploymentContract;

import java.time.LocalDate;
import java.time.YearMonth;

public final class ContractPeriod {
    private ContractPeriod() {}

    public static boolean overlaps(LocalDate startA, LocalDate endA, LocalDate startB, LocalDate endB) {
        return !startA.isAfter(orMax(endB)) && !startB.isAfter(orMax(endA));
    }

    public static boolean contains(EmploymentContract contract, LocalDate date) {
        return !date.isBefore(contract.getInitDate()) && !date.isAfter(orMax(contract.getEndDate()));
    }

    public static boolean intersects(EmploymentContract contract, YearMonth month) {
        return overlaps(contract.getInitDate(), contract.getEndDate(), month.atDay(1), month.atEndOfMonth());
    }

    private static LocalDate orMax(LocalDate date) {
        return date == null ? LocalDate.MAX : date;
    }
}
