package pedro.cost.control.domain.cost.share.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class CostSharePersonInputDTO {
    @NotBlank(message = "O nome da pessoa é obrigatório")
    @Size(max = 255, message = "O nome da pessoa deve ter no máximo 255 caracteres")
    private String name;
}
