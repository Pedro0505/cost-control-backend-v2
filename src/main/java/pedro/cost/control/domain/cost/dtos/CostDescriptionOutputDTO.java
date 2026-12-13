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
    private Long usageCount;
    private Long costCategoryId;
    private String costCategoryName;
}
