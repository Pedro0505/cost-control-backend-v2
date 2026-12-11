package pedro.cost.control.domain.cost.export.dtos;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class CostExportResultOutputDTO {
    private Long sourceCostId;
    private Integer createdCount;
    private Integer skippedCount;
    /** Um item por mês informado (sem repetições), em ordem cronológica. */
    private List<CostExportResultTargetOutputDTO> targets;
}
