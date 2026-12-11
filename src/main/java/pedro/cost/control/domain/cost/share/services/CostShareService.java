package pedro.cost.control.domain.cost.share.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.config.exceptions.ResourceNotFoundException;
import pedro.cost.control.domain.cost.dtos.CostOutputDTO;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.dtos.CostShareInputDTO;
import pedro.cost.control.domain.cost.share.dtos.CostShareOutputDTO;
import pedro.cost.control.domain.cost.share.dtos.MonthReceivablesOutputDTO;
import pedro.cost.control.domain.cost.share.dtos.PersonReceivableOutputDTO;
import pedro.cost.control.domain.cost.share.dtos.PersonReceivableOutputDTO.PersonReceivableItemDTO;
import pedro.cost.control.domain.cost.share.entities.CostShare;
import pedro.cost.control.domain.cost.share.entities.CostSharePerson;
import pedro.cost.control.domain.cost.share.repositories.CostShareRepository;
import pedro.cost.control.domain.user.entities.User;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Regras da divisão de custos com outras pessoas.
 * <p>
 * O {@code amount} do custo é sempre o total pago pelo usuário. Cada {@link CostShare} é a parte de outra pessoa
 * dentro desse total, então: {@code ownAmount = amount - soma(shares)}.
 */
@Service
@RequiredArgsConstructor
public class CostShareService {

    private final CostShareRepository costShareRepository;
    private final CostSharePersonService costSharePersonService;
    private final CostRepository costRepository;

    /**
     * Substitui as divisões do custo pelas informadas. Divisões de uma pessoa que já existia são atualizadas
     * (mantendo o status de reembolso quando ele não é informado); as que não vieram são removidas.
     */
    public void replaceShares(Cost cost, List<CostShareInputDTO> inputs, User user) {
        List<CostShareInputDTO> safeInputs = inputs == null ? Collections.emptyList() : inputs;

        Map<Long, CostShare> existingByPerson = cost.getShares().stream()
                .collect(Collectors.toMap(share -> share.getPerson().getId(), Function.identity()));

        Set<Long> seenPersons = new HashSet<>();
        List<CostShare> result = new ArrayList<>();

        for (CostShareInputDTO input : safeInputs) {
            CostSharePerson person = costSharePersonService.resolve(input.getPersonId(), input.getPersonName(), user);

            if (!seenPersons.add(person.getId())) {
                throw new BadRequestException("A pessoa \"" + person.getName() + "\" foi informada mais de uma vez no mesmo custo");
            }

            CostShare share = existingByPerson.get(person.getId());

            if (share == null) {
                share = CostShare.builder()
                        .cost(cost)
                        .person(person)
                        .reimbursed(Boolean.TRUE.equals(input.getReimbursed()))
                        .build();
            } else if (input.getReimbursed() != null) {
                share.setReimbursed(input.getReimbursed());
            }

            share.setAmount(input.getAmount());
            result.add(share);
        }

        cost.getShares().clear();
        cost.getShares().addAll(result);

        validateTotal(cost);
    }

    /** Garante que a soma das partes de terceiros não ultrapasse o total pago no custo. */
    public void validateTotal(Cost cost) {
        BigDecimal shared = sharedAmount(cost);

        if (shared.compareTo(cost.getAmount()) > 0) {
            throw new BadRequestException(
                    "A soma das partes de outras pessoas (" + shared + ") não pode ser maior que o valor do custo (" + cost.getAmount() + ")"
            );
        }
    }

    /** Copia as divisões de um custo para outro (usado na importação de recorrentes), sem reembolso. */
    public void copyShares(Cost source, Cost target) {
        source.getShares().forEach(share -> target.getShares().add(CostShare.builder()
                .cost(target)
                .person(share.getPerson())
                .amount(share.getAmount())
                .reimbursed(false)
                .build()));
    }

    public static BigDecimal sharedAmount(Cost cost) {
        return cost.getShares().stream()
                .map(CostShare::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<CostShareOutputDTO> toOutput(Cost cost) {
        return cost.getShares().stream()
                .sorted(Comparator.comparing(share -> share.getPerson().getName()))
                .map(share -> new CostShareOutputDTO(
                        share.getId(),
                        cost.getId(),
                        share.getPerson().getId(),
                        share.getPerson().getName(),
                        share.getAmount(),
                        share.getReimbursed()
                ))
                .toList();
    }

    /** Preenche nas linhas de custo as divisões, o valor compartilhado e a parte do próprio usuário. */
    public List<CostOutputDTO> enrich(List<CostOutputDTO> costs) {
        if (costs.isEmpty()) {
            return costs;
        }

        List<Long> costIds = costs.stream().map(CostOutputDTO::getId).toList();
        Map<Long, List<CostShareOutputDTO>> sharesByCost = costShareRepository.findAllOutputByCostIds(costIds).stream()
                .collect(Collectors.groupingBy(CostShareOutputDTO::getCostId));

        costs.forEach(cost -> cost.applyShares(sharesByCost.getOrDefault(cost.getId(), Collections.emptyList())));

        return costs;
    }

    @Transactional
    public CostShareOutputDTO setReimbursed(Long shareId, Boolean reimbursed, Long userId) {
        CostShare share = costShareRepository.findByIdAndUserId(shareId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Divisão de custo não encontrada"));

        share.setReimbursed(Boolean.TRUE.equals(reimbursed));
        costShareRepository.save(share);

        return new CostShareOutputDTO(
                share.getId(),
                share.getCost().getId(),
                share.getPerson().getId(),
                share.getPerson().getName(),
                share.getAmount(),
                share.getReimbursed()
        );
    }

    /** Resumo do mês: quanto o usuário pagou, quanto é dele e quanto cada pessoa deve devolver. */
    public MonthReceivablesOutputDTO getMonthReceivables(Integer year, Integer month, Long userId) {
        List<CostOutputDTO> costs = enrich(costRepository.findAllCostByYearMonth(year, month, userId));
        Map<Long, CostOutputDTO> costsById = costs.stream()
                .collect(Collectors.toMap(CostOutputDTO::getId, Function.identity()));

        Map<Long, List<CostShareOutputDTO>> sharesByPerson = costs.stream()
                .flatMap(cost -> cost.getShares().stream())
                .collect(Collectors.groupingBy(CostShareOutputDTO::getPersonId, LinkedHashMap::new, Collectors.toList()));

        List<PersonReceivableOutputDTO> people = sharesByPerson.values().stream()
                .map(shares -> toPersonReceivable(shares, costsById))
                .sorted(Comparator.comparing(PersonReceivableOutputDTO::getPending).reversed()
                        .thenComparing(PersonReceivableOutputDTO::getPersonName))
                .toList();

        BigDecimal totalPaid = sum(costs.stream().map(CostOutputDTO::getAmount).toList());
        BigDecimal totalShared = sum(people.stream().map(PersonReceivableOutputDTO::getTotal).toList());
        BigDecimal totalReimbursed = sum(people.stream().map(PersonReceivableOutputDTO::getReimbursed).toList());

        return MonthReceivablesOutputDTO.builder()
                .year(year)
                .month(month)
                .totalPaid(totalPaid)
                .ownAmount(totalPaid.subtract(totalShared))
                .totalShared(totalShared)
                .totalReimbursed(totalReimbursed)
                .totalPending(totalShared.subtract(totalReimbursed))
                .people(people)
                .build();
    }

    private static PersonReceivableOutputDTO toPersonReceivable(List<CostShareOutputDTO> shares, Map<Long, CostOutputDTO> costsById) {
        CostShareOutputDTO first = shares.get(0);
        BigDecimal total = sum(shares.stream().map(CostShareOutputDTO::getAmount).toList());
        BigDecimal reimbursed = sum(shares.stream()
                .filter(share -> Boolean.TRUE.equals(share.getReimbursed()))
                .map(CostShareOutputDTO::getAmount)
                .toList());

        List<PersonReceivableItemDTO> items = shares.stream()
                .map(share -> {
                    CostOutputDTO cost = costsById.get(share.getCostId());

                    return PersonReceivableItemDTO.builder()
                            .shareId(share.getId())
                            .costId(share.getCostId())
                            .costDescription(cost.getDescription())
                            .costAmount(cost.getAmount())
                            .amount(share.getAmount())
                            .reimbursed(share.getReimbursed())
                            .build();
                })
                .toList();

        return PersonReceivableOutputDTO.builder()
                .personId(first.getPersonId())
                .personName(first.getPersonName())
                .total(total)
                .reimbursed(reimbursed)
                .pending(total.subtract(reimbursed))
                .items(items)
                .build();
    }

    private static BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
