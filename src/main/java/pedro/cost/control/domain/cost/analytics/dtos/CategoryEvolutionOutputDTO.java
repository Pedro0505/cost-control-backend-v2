package pedro.cost.control.domain.cost.analytics.dtos;

import java.util.List;

public record CategoryEvolutionOutputDTO(
        List<MonthTotalsDTO> months,
        List<CategorySeriesDTO> series
) {
}
