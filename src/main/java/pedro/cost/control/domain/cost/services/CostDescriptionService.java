package pedro.cost.control.domain.cost.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.ConflictException;
import pedro.cost.control.config.exceptions.ResourceNotFoundException;
import pedro.cost.control.domain.cost.category.entities.CostCategory;
import pedro.cost.control.domain.cost.category.services.CostCategoryService;
import pedro.cost.control.domain.cost.dtos.CostDescriptionOutputDTO;
import pedro.cost.control.domain.cost.entities.CostDescription;
import pedro.cost.control.domain.cost.repositories.CostDescriptionRepository;
import pedro.cost.control.domain.user.entities.User;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CostDescriptionService {

    private final CostDescriptionRepository costDescriptionRepository;
    private final CostCategoryService costCategoryService;

    public record CreationResult(CostDescriptionOutputDTO description, boolean created) {}

    public List<CostDescriptionOutputDTO> list(Long userId, String search) {
        String normalizedSearch = (search == null || search.isBlank()) ? null : normalize(search);

        return costDescriptionRepository.findAllWithUsageByUserId(userId, normalizedSearch);
    }

    /**
     * Cria a descrição. Se já existir uma equivalente (ignorando maiúsculas/espaços), devolve a existente.
     */
    @Transactional
    public CreationResult create(String name, User user) {
        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        return costDescriptionRepository.findByUserIdAndNormalizedName(user.getId(), normalizedName)
                .map(existing -> new CreationResult(toOutput(existing), false))
                .orElseGet(() -> new CreationResult(toOutput(save(cleanName, normalizedName, user)), true));
    }

    @Transactional
    public CostDescriptionOutputDTO rename(Long id, String name, Long userId) {
        CostDescription description = findByIdAndUserId(id, userId);
        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        costDescriptionRepository.findByUserIdAndNormalizedName(userId, normalizedName)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Já existe uma descrição chamada \"" + other.getName() + "\"");
                });

        description.setName(cleanName);
        description.setNormalizedName(normalizedName);
        costDescriptionRepository.save(description);
        costDescriptionRepository.renameCostsUsing(id, cleanName);

        return toOutput(description);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        CostDescription description = findByIdAndUserId(id, userId);
        long usage = costDescriptionRepository.countCostsUsing(id);

        if (usage > 0) {
            throw new ConflictException(
                    "A descrição \"" + description.getName() + "\" está sendo usada por " + usage + " custo(s) e não pode ser removida"
            );
        }

        costDescriptionRepository.delete(description);
    }

    /**
     * Resolve a descrição a ser usada em um custo: pelo id escolhido no drop-down ou, se não houver id,
     * pelo nome digitado (reaproveitando uma existente equivalente ou criando uma nova).
     */
    @Transactional
    public CostDescription resolve(Long costDescriptionId, String name, User user) {
        if (costDescriptionId != null) {
            return findByIdAndUserId(costDescriptionId, user.getId());
        }

        if (name == null || name.isBlank()) {
            throw new BadRequestException("Informe uma descrição existente (costDescriptionId) ou o nome de uma nova (description)");
        }

        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        return costDescriptionRepository.findByUserIdAndNormalizedName(user.getId(), normalizedName)
                .orElseGet(() -> save(cleanName, normalizedName, user));
    }

    @Transactional
    public CostDescriptionOutputDTO assignCategory(Long id, Long costCategoryId, String categoryName, User user) {
        CostDescription description = findByIdAndUserId(id, user.getId());
        applyCategory(description, costCategoryId, categoryName, user);

        return toOutput(description);
    }

    @Transactional
    public void applyCategory(CostDescription description, Long costCategoryId, String categoryName, User user) {
        CostCategory category = costCategoryService.resolve(costCategoryId, categoryName, user);
        description.setCostCategory(category);
        costDescriptionRepository.save(description);
    }

    public CostDescription findByIdAndUserId(Long id, Long userId) {
        return costDescriptionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Descrição de custo não encontrada"));
    }

    private CostDescription save(String name, String normalizedName, User user) {
        return costDescriptionRepository.save(CostDescription.builder()
                .name(name)
                .normalizedName(normalizedName)
                .user(user)
                .build());
    }

    private CostDescriptionOutputDTO toOutput(CostDescription description) {
        CostCategory category = description.getCostCategory();
        return new CostDescriptionOutputDTO(
                description.getId(),
                description.getName(),
                costDescriptionRepository.countCostsUsing(description.getId()),
                category == null ? null : category.getId(),
                category == null ? null : category.getName()
        );
    }

    static String clean(String name) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("O nome da descrição é obrigatório");
        }

        return name.trim().replaceAll(" +", " ");
    }

    static String normalize(String name) {
        return clean(name).toLowerCase(Locale.ROOT);
    }
}
