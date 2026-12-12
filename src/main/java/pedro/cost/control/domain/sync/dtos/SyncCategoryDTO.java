package pedro.cost.control.domain.sync.dtos;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public record SyncCategoryDTO(
        @NotBlank String name,
        List<String> descriptions
) {
}
