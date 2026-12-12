package pedro.cost.control.domain.cost.category.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class CostCategoryInputDTO {
    @NotBlank(message = "O nome da categoria é obrigatório")
    @Size(max = 255, message = "O nome da categoria deve ter no máximo 255 caracteres")
    private String name;
}
