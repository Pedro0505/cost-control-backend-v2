package pedro.cost.control.domain.cost.share.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CostSharePersonOutputDTO {
    private Long id;
    private String name;
    /** Em quantos custos a pessoa aparece (útil para ordenar o drop-down pelas mais usadas). */
    private Long usageCount;
}
