package pedro.cost.control.domain.cost.share.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.ConflictException;
import pedro.cost.control.config.exceptions.ResourceNotFoundException;
import pedro.cost.control.domain.cost.share.dtos.CostSharePersonOutputDTO;
import pedro.cost.control.domain.cost.share.entities.CostSharePerson;
import pedro.cost.control.domain.cost.share.repositories.CostSharePersonRepository;
import pedro.cost.control.domain.user.entities.User;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CostSharePersonService {

    private final CostSharePersonRepository costSharePersonRepository;

    public record CreationResult(CostSharePersonOutputDTO person, boolean created) {}

    public List<CostSharePersonOutputDTO> list(Long userId, String search) {
        String normalizedSearch = (search == null || search.isBlank()) ? null : normalize(search);

        return costSharePersonRepository.findAllWithUsageByUserId(userId, normalizedSearch);
    }

    /**
     * Cria a pessoa. Se já existir uma equivalente (ignorando maiúsculas/espaços), devolve a existente.
     */
    @Transactional
    public CreationResult create(String name, User user) {
        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        return costSharePersonRepository.findByUserIdAndNormalizedName(user.getId(), normalizedName)
                .map(existing -> new CreationResult(toOutput(existing), false))
                .orElseGet(() -> new CreationResult(toOutput(save(cleanName, normalizedName, user)), true));
    }

    @Transactional
    public CostSharePersonOutputDTO rename(Long id, String name, Long userId) {
        CostSharePerson person = findByIdAndUserId(id, userId);
        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        costSharePersonRepository.findByUserIdAndNormalizedName(userId, normalizedName)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Já existe uma pessoa chamada \"" + other.getName() + "\"");
                });

        person.setName(cleanName);
        person.setNormalizedName(normalizedName);
        costSharePersonRepository.save(person);

        return toOutput(person);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        CostSharePerson person = findByIdAndUserId(id, userId);
        long usage = costSharePersonRepository.countSharesUsing(id);

        if (usage > 0) {
            throw new ConflictException(
                    "A pessoa \"" + person.getName() + "\" está vinculada a " + usage + " custo(s) e não pode ser removida"
            );
        }

        costSharePersonRepository.delete(person);
    }

    /**
     * Resolve a pessoa de uma divisão: pelo id escolhido no drop-down ou, se não houver id,
     * pelo nome digitado (reaproveitando uma existente equivalente ou criando uma nova).
     */
    @Transactional
    public CostSharePerson resolve(Long personId, String name, User user) {
        if (personId != null) {
            return findByIdAndUserId(personId, user.getId());
        }

        if (name == null || name.isBlank()) {
            throw new BadRequestException("Informe uma pessoa existente (personId) ou o nome de uma nova (personName)");
        }

        String cleanName = clean(name);
        String normalizedName = normalize(cleanName);

        return costSharePersonRepository.findByUserIdAndNormalizedName(user.getId(), normalizedName)
                .orElseGet(() -> save(cleanName, normalizedName, user));
    }

    public CostSharePerson findByIdAndUserId(Long id, Long userId) {
        return costSharePersonRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Pessoa não encontrada"));
    }

    private CostSharePerson save(String name, String normalizedName, User user) {
        return costSharePersonRepository.save(CostSharePerson.builder()
                .name(name)
                .normalizedName(normalizedName)
                .user(user)
                .build());
    }

    private CostSharePersonOutputDTO toOutput(CostSharePerson person) {
        return new CostSharePersonOutputDTO(
                person.getId(),
                person.getName(),
                costSharePersonRepository.countSharesUsing(person.getId())
        );
    }

    static String clean(String name) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("O nome da pessoa é obrigatório");
        }

        return name.trim().replaceAll(" +", " ");
    }

    static String normalize(String name) {
        return clean(name).toLowerCase(Locale.ROOT);
    }
}
