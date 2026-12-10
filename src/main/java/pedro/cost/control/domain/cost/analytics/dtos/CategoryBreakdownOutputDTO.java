package pedro.cost.control.domain.cost.analytics.dtos;

import java.math.BigDecimal;
import java.util.List;

/**
 * Distribuição dos custos de um mês por categoria.
 *
 * @param incomeCommitmentPercentage % da renda do mês comprometida com custos (null se não houver renda)
 */
public record CategoryBreakdownOutputDTO(
        Integer year,
        Integer month,
        BigDecimal totalCost,
        BigDecimal totalIncome,
        BigDecimal totalPaid,
        BigDecimal totalPending,
        BigDecimal recurrentTotal,
        BigDecimal nonRecurrentTotal,
        BigDecimal incomeCommitmentPercentage,
        Long categoryCount,
        List<CategoryShareDTO> categories
) {
}
