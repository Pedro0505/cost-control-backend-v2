package pedro.cost.control.domain.cost.category.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CostCategoryOutputDTO {
    private Long id;
    private String name;
    private Long descriptionCount;
    private Long costCount;
}
