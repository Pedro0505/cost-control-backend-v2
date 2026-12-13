package pedro.cost.control.domain.cost.category.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.ConflictException;
import pedro.cost.control.config.exceptions.ResourceNotFoundException;
import pedro.cost.control.domain.cost.category.dtos.CostCategoryOutputDTO;
import pedro.cost.control.domain.cost.category.entities.CostCategory;
import pedro.cost.control.domain.cost.category.repositories.CostCategoryRepository;
import pedro.cost.control.domain.user.entities.User;
import pedro.cost.control.utils.TextNormalizer;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CostCategoryService {

    private final CostCategoryRepository costCategoryRepository;

    public record CreationResult(CostCategoryOutputDTO category, boolean created) {}

    public List<CostCategoryOutputDTO> list(Long userId) {
        return costCategoryRepository.findAllWithUsageByUserId(userId);
    }

    @Transactional
    public CreationResult create(String name, User user) {
        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        return costCategoryRepository.findByUserIdAndNormalizedName(user.getId(), normalizedName)
                .map(existing -> new CreationResult(toOutput(existing, user.getId()), false))
                .orElseGet(() -> new CreationResult(toOutput(save(cleanName, normalizedName, user), user.getId()), true));
    }

    @Transactional
    public CostCategoryOutputDTO rename(Long id, String name, Long userId) {
        CostCategory category = findByIdAndUserId(id, userId);
        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        costCategoryRepository.findByUserIdAndNormalizedName(userId, normalizedName)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Já existe uma categoria chamada \"" + other.getName() + "\"");
                });

        category.setName(cleanName);
        category.setNormalizedName(normalizedName);
        costCategoryRepository.save(category);

        return toOutput(category, userId);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        CostCategory category = findByIdAndUserId(id, userId);
        costCategoryRepository.detachDescriptions(category.getId());
        costCategoryRepository.delete(category);
    }

    @Transactional
    public CostCategory resolve(Long costCategoryId, String name, User user) {
        if (costCategoryId != null) {
            return findByIdAndUserId(costCategoryId, user.getId());
        }

        if (name == null || name.isBlank()) {
            return null;
        }

        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        return costCategoryRepository.findByUserIdAndNormalizedName(user.getId(), normalizedName)
                .orElseGet(() -> save(cleanName, normalizedName, user));
    }

    public CostCategory findByIdAndUserId(Long id, Long userId) {
        return costCategoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria de custo não encontrada"));
    }

    private CostCategory save(String name, String normalizedName, User user) {
        return costCategoryRepository.save(CostCategory.builder()
                .name(name)
                .normalizedName(normalizedName)
                .user(user)
                .build());
    }

    private CostCategoryOutputDTO toOutput(CostCategory category, Long userId) {
        return costCategoryRepository.findAllWithUsageByUserId(userId).stream()
                .filter(dto -> dto.getId().equals(category.getId()))
                .findFirst()
                .orElseGet(() -> new CostCategoryOutputDTO(category.getId(), category.getName(), 0L, 0L));
    }

    public static String clean(String name) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("O nome da categoria é obrigatório");
        }

        return name.trim().replaceAll(" +", " ");
    }

    public static String normalize(String name) {
        return TextNormalizer.key(clean(name));
    }
}
