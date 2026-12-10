package pedro.cost.control.domain.cost.analytics.dtos;

import java.util.List;

/**
 * Evolução mensal dos custos por categoria.
 * {@code months} define o eixo X; cada série traz {@code values} na mesma ordem.
 */
public record CategoryEvolutionOutputDTO(
        List<MonthTotalsDTO> months,
        List<CategorySeriesDTO> series
) {
}
