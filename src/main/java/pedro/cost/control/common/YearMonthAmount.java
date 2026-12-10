package pedro.cost.control.common;

import java.math.BigDecimal;

/** Projeção genérica de um valor somado por ano/mês. */
public record YearMonthAmount(Integer year, Integer month, BigDecimal amount) {
}
