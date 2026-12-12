package pedro.cost.control.domain.cost.category.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pedro.cost.control.common.MonetaryCalculationRules;
import pedro.cost.control.common.YearMonthAmount;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.cost.analytics.dtos.CostShareCategoryAggregate;
import pedro.cost.control.domain.cost.category.dtos.CategoryPeriodAggregate;
import pedro.cost.control.domain.cost.category.dtos.CategoryPeriodAnalyticsOutputDTO;
import pedro.cost.control.domain.cost.category.dtos.PeriodCategoryDTO;
import pedro.cost.control.domain.cost.category.dtos.PeriodDescriptionDTO;
import pedro.cost.control.domain.cost.category.dtos.PeriodMonthDTO;
import pedro.cost.control.domain.cost.repositories.CostRepository;
import pedro.cost.control.domain.cost.share.repositories.CostShareRepository;
import pedro.cost.control.domain.income.services.IncomeService;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryPeriodAnalyticsService {

    public static final String UNCATEGORIZED_NAME = "Sem categoria";
    static final String NO_DESCRIPTION_NAME = "Sem descrição";
    static final int MAX_PERIOD_MONTHS = 240;

    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    private final CostRepository costRepository;
    private final CostShareRepository costShareRepository;
    private final IncomeService incomeService;

    private record ShareKey(Integer year, Integer month, Long costDescriptionId, Boolean paid, Boolean recurrent) {}

    private record CategoryKey(Long id, String name) {}

    private record DescriptionKey(Long id, String name) {}

    private static final class Totals {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal recurrent = BigDecimal.ZERO;
        long count = 0;

        void add(CategoryPeriodAggregate row) {
            total = total.add(row.total());
            if (Boolean.TRUE.equals(row.paid())) paid = paid.add(row.total());
            if (Boolean.TRUE.equals(row.recurrent())) recurrent = recurrent.add(row.total());
            count += row.costCount();
        }

        BigDecimal pending() {
            return total.subtract(paid);
        }
    }

    private static final class CategoryData {
        final Totals totals = new Totals();
        final Map<YearMonth, BigDecimal> byMonth = new LinkedHashMap<>();
        final Map<DescriptionKey, Totals> byDescription = new LinkedHashMap<>();
    }

    public CategoryPeriodAnalyticsOutputDTO getPeriodAnalytics(Integer startYear, Integer startMonth,
                                                               Integer endYear, Integer endMonth, Long userId) {
        YearMonth start = toYearMonth(startYear, startMonth);
        YearMonth end = toYearMonth(endYear, endMonth);
        if (start.isAfter(end)) {
            throw new BadRequestException("O período inicial deve ser anterior ou igual ao período final");
        }
        if (ChronoUnit.MONTHS.between(start, end) + 1 > MAX_PERIOD_MONTHS) {
            throw new BadRequestException("O período máximo é de " + MAX_PERIOD_MONTHS + " meses");
        }

        List<YearMonth> months = monthsBetween(start, end);
        List<CategoryPeriodAggregate> rows = findAggregates(start, end, userId);
        Map<YearMonth, BigDecimal> incomeByMonth = incomeByMonth(start, end, userId);

        Totals overall = new Totals();
        Map<YearMonth, Totals> byMonth = new LinkedHashMap<>();
        Map<CategoryKey, CategoryData> byCategory = new LinkedHashMap<>();

        for (CategoryPeriodAggregate row : rows) {
            YearMonth ym = YearMonth.of(row.year(), row.month());
            overall.add(row);
            byMonth.computeIfAbsent(ym, k -> new Totals()).add(row);

            CategoryData data = byCategory.computeIfAbsent(
                    new CategoryKey(row.categoryId(), Objects.requireNonNullElse(row.categoryName(), UNCATEGORIZED_NAME)),
                    k -> new CategoryData());
            data.totals.add(row);
            data.byMonth.merge(ym, row.total(), BigDecimal::add);
            data.byDescription.computeIfAbsent(
                    new DescriptionKey(row.costDescriptionId(), Objects.requireNonNullElse(row.descriptionName(), NO_DESCRIPTION_NAME)),
                    k -> new Totals()).add(row);
        }

        List<PeriodMonthDTO> monthDTOs = months.stream()
                .map(ym -> {
                    Totals t = byMonth.getOrDefault(ym, new Totals());
                    BigDecimal income = incomeByMonth.getOrDefault(ym, BigDecimal.ZERO);
                    return new PeriodMonthDTO(ym.getYear(), ym.getMonthValue(), t.total, income, percentage(t.total, income), t.count);
                })
                .toList();

        List<PeriodCategoryDTO> categories = byCategory.entrySet().stream()
                .map(e -> toCategory(e.getKey(), e.getValue(), months, overall.total))
                .sorted(Comparator.comparing(PeriodCategoryDTO::total).reversed().thenComparing(PeriodCategoryDTO::name))
                .toList();

        BigDecimal income = incomeByMonth.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal uncategorized = categories.stream()
                .filter(PeriodCategoryDTO::uncategorized)
                .map(PeriodCategoryDTO::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<PeriodMonthDTO> withCost = monthDTOs.stream().filter(m -> m.total().signum() > 0).toList();

        return new CategoryPeriodAnalyticsOutputDTO(
                start.getYear(),
                start.getMonthValue(),
                end.getYear(),
                end.getMonthValue(),
                months.size(),
                overall.total,
                overall.paid,
                overall.pending(),
                overall.recurrent,
                income,
                percentage(overall.total, income),
                average(overall.total, months.size()),
                uncategorized,
                overall.count,
                withCost.stream().max(Comparator.comparing(PeriodMonthDTO::total)).orElse(null),
                withCost.stream().min(Comparator.comparing(PeriodMonthDTO::total)).orElse(null),
                monthDTOs,
                categories
        );
    }

    private PeriodCategoryDTO toCategory(CategoryKey key, CategoryData data, List<YearMonth> months, BigDecimal overallTotal) {
        List<BigDecimal> monthly = months.stream().map(ym -> data.byMonth.getOrDefault(ym, BigDecimal.ZERO)).toList();
        long monthsWithCost = monthly.stream().filter(v -> v.signum() > 0).count();

        List<PeriodDescriptionDTO> descriptions = data.byDescription.entrySet().stream()
                .map(e -> new PeriodDescriptionDTO(
                        e.getKey().id(),
                        e.getKey().name(),
                        e.getValue().total,
                        percentage(e.getValue().total, data.totals.total),
                        e.getValue().count))
                .sorted(Comparator.comparing(PeriodDescriptionDTO::total).reversed().thenComparing(PeriodDescriptionDTO::name))
                .toList();

        return new PeriodCategoryDTO(
                key.id(),
                key.name(),
                key.id() == null,
                data.totals.total,
                data.totals.paid,
                data.totals.pending(),
                percentage(data.totals.total, overallTotal),
                average(data.totals.total, months.size()),
                monthsWithCost,
                data.totals.count,
                monthly,
                descriptions
        );
    }

    private List<CategoryPeriodAggregate> findAggregates(YearMonth start, YearMonth end, Long userId) {
        List<CategoryPeriodAggregate> rows = costRepository.findCostCategoryAggregatesByPeriod(key(start), key(end), userId);
        Map<ShareKey, BigDecimal> sharedByKey = costShareRepository
                .findCategoryShareAggregatesByPeriod(key(start), key(end), userId).stream()
                .collect(Collectors.toMap(
                        share -> new ShareKey(share.year(), share.month(), share.costDescriptionId(), share.paid(), share.recurrent()),
                        CostShareCategoryAggregate::total,
                        BigDecimal::add
                ));

        if (sharedByKey.isEmpty()) {
            return rows;
        }

        return rows.stream()
                .map(row -> {
                    BigDecimal shared = sharedByKey.get(
                            new ShareKey(row.year(), row.month(), row.costDescriptionId(), row.paid(), row.recurrent()));
                    return shared == null ? row : row.withTotal(row.total().subtract(shared));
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

    static BigDecimal percentage(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() == 0) return null;
        return part.multiply(ONE_HUNDRED)
                .divide(whole, MonetaryCalculationRules.MONEY_SCALE, MonetaryCalculationRules.MONEY_ROUNDING);
    }

    private static BigDecimal average(BigDecimal total, int count) {
        if (count == 0) return BigDecimal.ZERO;
        return total.divide(BigDecimal.valueOf(count), MonetaryCalculationRules.MONEY_SCALE, MonetaryCalculationRules.MONEY_ROUNDING);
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

    private static YearMonth toYearMonth(Integer year, Integer month) {
        if (year == null || month == null) {
            throw new BadRequestException("Ano e mês são obrigatórios");
        }
        if (month < 1 || month > 12) {
            throw new BadRequestException("Os meses permitidos são entre 1-12");
        }
        return YearMonth.of(year, month);
    }
}
