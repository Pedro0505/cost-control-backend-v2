package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SyncCategoryDTO(
        @NotBlank @Size(max = 255) String name,
        List<@Size(max = 255) String> descriptions
) {
}
