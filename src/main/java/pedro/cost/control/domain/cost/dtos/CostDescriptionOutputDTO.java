package pedro.cost.control.domain.cost.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CostDescriptionOutputDTO {
    private Long id;
    private String name;
    /** Quantos custos usam esta descrição (útil para ordenar o drop-down pelas mais usadas). */
    private Long usageCount;
    private Long costCategoryId;
    private String costCategoryName;
}
