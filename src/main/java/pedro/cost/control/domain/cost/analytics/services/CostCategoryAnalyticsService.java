package pedro.cost.control.domain.cost.analytics.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.common.MonetaryCalculationRules;
import pedro.cost.control.common.YearMonthAmount;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryBreakdownOutputDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryComparisonDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryComparisonOutputDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryEvolutionOutputDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryHistoryOutputDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryMonthDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategorySeriesDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryShareDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryVariationStatus;
import pedro.cost.control.domain.cost.analytics.dtos.CostCategoryAggregate;
import pedro.cost.control.domain.cost.analytics.dtos.CostShareCategoryAggregate;
import pedro.cost.control.domain.cost.analytics.dtos.MonthTotalsDTO;
import pedro.cost.control.domain.cost.entities.CostDescription;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.services.CostDescriptionService;
import pedro.cost.control.domain.cost.share.repositories.CostShareRepository;
import pedro.cost.control.domain.income.services.IncomeService;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Agregações dos custos por categoria (descrição do catálogo) para os gráficos da tela de análise.
 * <p>
 * Os valores consideram apenas a parte do usuário: as partes de outras pessoas ({@code CostShare})
 * são deduzidas do total pago em cada custo.
 */
@Service
@RequiredArgsConstructor
public class CostCategoryAnalyticsService {

    static final String UNCATEGORIZED_NAME = "Sem categoria";
    static final String OTHERS_NAME = "Outros";
    static final int DEFAULT_TOP = 8;
    static final int MAX_TOP = 20;
    static final int DEFAULT_PERIOD_MONTHS = 12;
    static final int MAX_PERIOD_MONTHS = 60;

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final CostRepository costRepository;
    private final IncomeService incomeService;
    private final CostDescriptionService costDescriptionService;
    private final CostShareRepository costShareRepository;

    private record CategoryKey(Long id, String name) {}

    private record AggregateKey(Integer year, Integer month, Long costDescriptionId, Boolean paid, Boolean recurrent) {}

    /** Acumulador mutável usado para somar as linhas agregadas de uma categoria. */
    private static final class Totals {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal recurrent = BigDecimal.ZERO;
        long count = 0;

        void add(CostCategoryAggregate row) {
            total = total.add(row.total());
            if (Boolean.TRUE.equals(row.paid())) paid = paid.add(row.total());
            if (Boolean.TRUE.equals(row.recurrent())) recurrent = recurrent.add(row.total());
            count += row.costCount();
        }

        BigDecimal pending() {
            return total.subtract(paid);
        }
    }

    // ------------------------------------------------------------------ distribuição do mês

    public CategoryBreakdownOutputDTO getBreakdown(Integer year, Integer month, Long userId) {
        YearMonth period = toYearMonth(year, month);
        List<CostCategoryAggregate> rows = findAggregates(period, period, userId);
        BigDecimal income = incomeService.findTotalIncomeByYearAndMonth(year, month, userId).orElse(BigDecimal.ZERO);

        Totals overall = new Totals();
        Map<CategoryKey, Totals> byCategory = new LinkedHashMap<>();
        rows.forEach(row -> {
            overall.add(row);
            byCategory.computeIfAbsent(keyOf(row), k -> new Totals()).add(row);
        });

        List<CategoryShareDTO> categories = byCategory.entrySet().stream()
                .map(e -> new CategoryShareDTO(
                        e.getKey().id(),
                        e.getKey().name(),
                        e.getValue().total,
                        e.getValue().paid,
                        e.getValue().pending(),
                        e.getValue().recurrent,
                        e.getValue().total.subtract(e.getValue().recurrent),
                        e.getValue().count,
                        percentage(e.getValue().total, overall.total),
                        percentage(e.getValue().total, income)
                ))
                .sorted(Comparator.comparing(CategoryShareDTO::total).reversed().thenComparing(CategoryShareDTO::name))
                .toList();

        return new CategoryBreakdownOutputDTO(
                year,
                month,
                overall.total,
                income,
                overall.paid,
                overall.pending(),
                overall.recurrent,
                overall.total.subtract(overall.recurrent),
                percentage(overall.total, income),
                (long) categories.size(),
                categories
        );
    }

    // ------------------------------------------------------------------ evolução no período

    public CategoryEvolutionOutputDTO getEvolution(Integer startYear, Integer startMonth,
                                                   Integer endYear, Integer endMonth,
                                                   Integer top, Long userId) {
        YearMonth[] range = resolveRange(startYear, startMonth, endYear, endMonth);
        int limit = resolveTop(top);
        List<YearMonth> months = monthsBetween(range[0], range[1]);
        List<CostCategoryAggregate> rows = findAggregates(range[0], range[1], userId);

        Map<YearMonth, BigDecimal> costByMonth = sumByMonth(rows);
        Map<YearMonth, BigDecimal> incomeByMonth = incomeByMonth(range[0], range[1], userId);

        Map<CategoryKey, Map<YearMonth, BigDecimal>> byCategory = new LinkedHashMap<>();
        rows.forEach(row -> byCategory
                .computeIfAbsent(keyOf(row), k -> new LinkedHashMap<>())
                .merge(YearMonth.of(row.year(), row.month()), row.total(), BigDecimal::add));

        List<Map.Entry<CategoryKey, Map<YearMonth, BigDecimal>>> ranked = byCategory.entrySet().stream()
                .sorted(Comparator.<Map.Entry<CategoryKey, Map<YearMonth, BigDecimal>>, BigDecimal>comparing(e -> sum(e.getValue().values()))
                        .reversed()
                        .thenComparing(e -> e.getKey().name()))
                .toList();

        List<CategorySeriesDTO> series = new ArrayList<>();
        ranked.stream().limit(limit)
                .forEach(e -> series.add(toSeries(e.getKey().id(), e.getKey().name(), false, e.getValue(), months)));

        if (ranked.size() > limit) {
            Map<YearMonth, BigDecimal> others = new LinkedHashMap<>();
            ranked.stream().skip(limit)
                    .flatMap(e -> e.getValue().entrySet().stream())
                    .forEach(e -> others.merge(e.getKey(), e.getValue(), BigDecimal::add));
            series.add(toSeries(null, OTHERS_NAME, true, others, months));
        }

        List<MonthTotalsDTO> monthTotals = months.stream()
                .map(ym -> monthTotals(ym, costByMonth, incomeByMonth))
                .toList();

        return new CategoryEvolutionOutputDTO(monthTotals, series);
    }

    // ------------------------------------------------------------------ comparação entre meses

    public CategoryComparisonOutputDTO getComparison(Integer year, Integer month,
                                                     Integer baseYear, Integer baseMonth, Long userId) {
        YearMonth current = toYearMonth(year, month);
        YearMonth base = (baseYear == null && baseMonth == null)
                ? current.minusMonths(1)
                : toYearMonth(requireParam(baseYear, "baseYear"), requireParam(baseMonth, "baseMonth"));

        if (base.equals(current)) {
            throw new BadRequestException("O mês base deve ser diferente do mês comparado");
        }

        Map<CategoryKey, BigDecimal> currentByCategory = sumByCategory(findAggregates(current, current, userId));
        Map<CategoryKey, BigDecimal> baseByCategory = sumByCategory(findAggregates(base, base, userId));

        Map<CategoryKey, Boolean> allKeys = new LinkedHashMap<>();
        currentByCategory.keySet().forEach(k -> allKeys.put(k, true));
        baseByCategory.keySet().forEach(k -> allKeys.put(k, true));

        List<CategoryComparisonDTO> categories = allKeys.keySet().stream()
                .map(key -> {
                    BigDecimal cur = currentByCategory.getOrDefault(key, BigDecimal.ZERO);
                    BigDecimal prev = baseByCategory.getOrDefault(key, BigDecimal.ZERO);
                    return new CategoryComparisonDTO(
                            key.id(), key.name(), cur, prev, cur.subtract(prev), variation(cur, prev), statusOf(cur, prev)
                    );
                })
                .sorted(Comparator.comparing((CategoryComparisonDTO c) -> c.difference().abs()).reversed()
                        .thenComparing(CategoryComparisonDTO::name))
                .toList();

        BigDecimal currentTotal = sum(currentByCategory.values());
        BigDecimal baseTotal = sum(baseByCategory.values());

        return new CategoryComparisonOutputDTO(
                monthTotals(current, currentTotal, userId),
                monthTotals(base, baseTotal, userId),
                currentTotal.subtract(baseTotal),
                variation(currentTotal, baseTotal),
                categories
        );
    }

    // ------------------------------------------------------------------ histórico de uma categoria

    public CategoryHistoryOutputDTO getCategoryHistory(Long costDescriptionId,
                                                       Integer startYear, Integer startMonth,
                                                       Integer endYear, Integer endMonth,
                                                       Long userId) {
        CostDescription description = costDescriptionService.findByIdAndUserId(costDescriptionId, userId);
        YearMonth[] range = resolveRange(startYear, startMonth, endYear, endMonth);
        List<YearMonth> months = monthsBetween(range[0], range[1]);
        List<CostCategoryAggregate> rows = findAggregates(range[0], range[1], userId);

        Map<YearMonth, BigDecimal> allCostsByMonth = sumByMonth(rows);
        Map<YearMonth, Totals> categoryByMonth = new LinkedHashMap<>();
        rows.stream()
                .filter(row -> costDescriptionId.equals(row.costDescriptionId()))
                .forEach(row -> categoryByMonth.computeIfAbsent(YearMonth.of(row.year(), row.month()), k -> new Totals()).add(row));

        List<CategoryMonthDTO> history = months.stream()
                .map(ym -> {
                    Totals t = categoryByMonth.getOrDefault(ym, new Totals());
                    return new CategoryMonthDTO(
                            ym.getYear(), ym.getMonthValue(), t.total, t.paid, t.pending(),
                            percentage(t.total, allCostsByMonth.getOrDefault(ym, BigDecimal.ZERO))
                    );
                })
                .toList();

        List<CategoryMonthDTO> withCost = history.stream().filter(m -> m.total().signum() > 0).toList();
        BigDecimal total = sum(history.stream().map(CategoryMonthDTO::total).toList());

        return new CategoryHistoryOutputDTO(
                description.getId(),
                description.getName(),
                total,
                average(total, withCost.size()),
                average(total, months.size()),
                (long) withCost.size(),
                withCost.stream().max(Comparator.comparing(CategoryMonthDTO::total)).orElse(null),
                withCost.stream().min(Comparator.comparing(CategoryMonthDTO::total)).orElse(null),
                history
        );
    }

    // ------------------------------------------------------------------ helpers

    /** Linhas agregadas já com as partes de outras pessoas deduzidas (apenas o que é do usuário). */
    private List<CostCategoryAggregate> findAggregates(YearMonth start, YearMonth end, Long userId) {
        List<CostCategoryAggregate> rows = costRepository.findCategoryAggregatesByPeriod(key(start), key(end), userId);
        Map<AggregateKey, BigDecimal> sharedByKey = costShareRepository
                .findCategoryShareAggregatesByPeriod(key(start), key(end), userId).stream()
                .collect(Collectors.toMap(
                        share -> new AggregateKey(share.year(), share.month(), share.costDescriptionId(), share.paid(), share.recurrent()),
                        CostShareCategoryAggregate::total,
                        BigDecimal::add
                ));

        if (sharedByKey.isEmpty()) {
            return rows;
        }

        return rows.stream()
                .map(row -> {
                    BigDecimal shared = sharedByKey.get(
                            new AggregateKey(row.year(), row.month(), row.costDescriptionId(), row.paid(), row.recurrent())
                    );
                    if (shared == null) {
                        return row;
                    }
                    return new CostCategoryAggregate(
                            row.year(), row.month(), row.costDescriptionId(), row.name(),
                            row.paid(), row.recurrent(), row.total().subtract(shared), row.costCount()
                    );
                })
                .toList();
    }

    private Map<YearMonth, BigDecimal> incomeByMonth(YearMonth start, YearMonth end, Long userId) {
        return incomeService.getTotalIncomeGroupedByMonth(start, end, userId).stream()
                .filter(row -> row.amount() != null)
                .collect(Collectors.toMap(
                        row -> YearMonth.of(row.year(), row.month()),
                        YearMonthAmount::amount,
                        BigDecimal::add
                ));
    }

    private MonthTotalsDTO monthTotals(YearMonth ym, Map<YearMonth, BigDecimal> costs, Map<YearMonth, BigDecimal> incomes) {
        BigDecimal cost = costs.getOrDefault(ym, BigDecimal.ZERO);
        BigDecimal income = incomes.getOrDefault(ym, BigDecimal.ZERO);
        return new MonthTotalsDTO(ym.getYear(), ym.getMonthValue(), cost, income, percentage(cost, income));
    }

    private MonthTotalsDTO monthTotals(YearMonth ym, BigDecimal cost, Long userId) {
        BigDecimal income = incomeService.findTotalIncomeByYearAndMonth(ym.getYear(), ym.getMonthValue(), userId)
                .orElse(BigDecimal.ZERO);
        return new MonthTotalsDTO(ym.getYear(), ym.getMonthValue(), cost, income, percentage(cost, income));
    }

    private static CategorySeriesDTO toSeries(Long id, String name, boolean others,
                                              Map<YearMonth, BigDecimal> values, List<YearMonth> months) {
        List<BigDecimal> aligned = months.stream().map(ym -> values.getOrDefault(ym, BigDecimal.ZERO)).toList();
        BigDecimal total = sum(aligned);
        return new CategorySeriesDTO(id, name, others, total, average(total, months.size()), aligned);
    }

    private static Map<YearMonth, BigDecimal> sumByMonth(List<CostCategoryAggregate> rows) {
        return rows.stream().collect(Collectors.toMap(
                row -> YearMonth.of(row.year(), row.month()),
                CostCategoryAggregate::total,
                BigDecimal::add
        ));
    }

    private static Map<CategoryKey, BigDecimal> sumByCategory(List<CostCategoryAggregate> rows) {
        return rows.stream().collect(Collectors.toMap(
                CostCategoryAnalyticsService::keyOf,
                CostCategoryAggregate::total,
                BigDecimal::add,
                LinkedHashMap::new
        ));
    }

    private static CategoryKey keyOf(CostCategoryAggregate row) {
        return new CategoryKey(row.costDescriptionId(), Objects.requireNonNullElse(row.name(), UNCATEGORIZED_NAME));
    }

    private static CategoryVariationStatus statusOf(BigDecimal current, BigDecimal base) {
        if (base.signum() == 0 && current.signum() > 0) return CategoryVariationStatus.NEW;
        if (current.signum() == 0 && base.signum() > 0) return CategoryVariationStatus.REMOVED;
        int cmp = current.compareTo(base);
        if (cmp > 0) return CategoryVariationStatus.INCREASED;
        if (cmp < 0) return CategoryVariationStatus.DECREASED;
        return CategoryVariationStatus.UNCHANGED;
    }

    static BigDecimal percentage(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) return null;
        return part.multiply(ONE_HUNDRED)
                .divide(whole, MonetaryCalculationRules.MONEY_SCALE, MonetaryCalculationRules.MONEY_ROUNDING);
    }

    static BigDecimal variation(BigDecimal current, BigDecimal base) {
        if (base == null || base.signum() == 0) return null;
        return percentage(current.subtract(base), base);
    }

    private static BigDecimal average(BigDecimal total, int count) {
        if (count == 0) return BigDecimal.ZERO;
        return total.divide(BigDecimal.valueOf(count), MonetaryCalculationRules.MONEY_SCALE, MonetaryCalculationRules.MONEY_ROUNDING);
    }

    private static BigDecimal sum(Collection<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static int key(YearMonth ym) {
        return ym.getYear() * 100 + ym.getMonthValue();
    }

    private static List<YearMonth> monthsBetween(YearMonth start, YearMonth end) {
        List<YearMonth> months = new ArrayList<>();
        for (YearMonth ym = start; !ym.isAfter(end); ym = ym.plusMonths(1)) {
            months.add(ym);
        }
        return months;
    }

    private static int resolveTop(Integer top) {
        if (top == null) return DEFAULT_TOP;
        if (top < 1 || top > MAX_TOP) {
            throw new BadRequestException("O parâmetro top deve estar entre 1 e " + MAX_TOP);
        }
        return top;
    }

    /** Período padrão: últimos 12 meses terminando no mês atual (ou no fim informado). */
    private static YearMonth[] resolveRange(Integer startYear, Integer startMonth, Integer endYear, Integer endMonth) {
        YearMonth end = (endYear == null && endMonth == null)
                ? YearMonth.now()
                : toYearMonth(requireParam(endYear, "endYear"), requireParam(endMonth, "endMonth"));
        YearMonth start = (startYear == null && startMonth == null)
                ? end.minusMonths(DEFAULT_PERIOD_MONTHS - 1L)
                : toYearMonth(requireParam(startYear, "startYear"), requireParam(startMonth, "startMonth"));

        if (start.isAfter(end)) {
            throw new BadRequestException("O período inicial deve ser anterior ou igual ao período final");
        }
        if (ChronoUnit.MONTHS.between(start, end) + 1 > MAX_PERIOD_MONTHS) {
            throw new BadRequestException("O período máximo é de " + MAX_PERIOD_MONTHS + " meses");
        }

        return new YearMonth[]{start, end};
    }

    private static YearMonth toYearMonth(Integer year, Integer month) {
        if (year == null || month == null) {
            throw new BadRequestException("Ano e mês são obrigatórios");
        }
        if (month < 1 || month > 12) {
            throw new BadRequestException("Os meses permitidos são entre 1-12");
        }
        return YearMonth.of(year, month);
    }

    private static <T> T requireParam(T value, String name) {
        if (value == null) {
            throw new BadRequestException("O parâmetro " + name + " é obrigatório quando o período é informado");
        }
        return value;
    }
}
