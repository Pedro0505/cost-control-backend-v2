package pedro.cost.control.domain.cost.repositories;

import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pedro.cost.control.domain.cost.analytics.dtos.CostCategoryAggregate;
import pedro.cost.control.domain.cost.category.dtos.CategoryPeriodAggregate;
import pedro.cost.control.domain.cost.dtos.CostOutputDTO;
import pedro.cost.control.domain.cost.entities.Cost;
import pedro.cost.control.domain.cost.enums.CostCalculationType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CostRepository extends JpaRepository<Cost, Long> {
    @Query(value = """
            SELECT new pedro.cost.control.domain.cost.dtos.CostOutputDTO(
                c.id,
                c.calculationType,
                c.amount,
                c.percentage,
                c.description,
                d.id,
                cat.id,
                cat.name,
                c.recurrent,
                c.paid,
                c.paymentDate,
                c.monthlyBalance.referenceYear,
                c.monthlyBalance.referenceMonth
            ) FROM Cost c
            LEFT JOIN c.costDescription d
            LEFT JOIN d.costCategory cat
            WHERE c.monthlyBalance.referenceMonth = :month
            AND c.monthlyBalance.referenceYear = :year
            AND c.user.id = :userId
            AND c.archivedWithContract IS NULL
            ORDER BY c.amount DESC
            """)
    List<CostOutputDTO> findAllCostByYearMonth(
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT new pedro.cost.control.domain.cost.dtos.CostOutputDTO(
                c.id,
                c.calculationType,
                c.amount,
                c.percentage,
                c.description,
                d.id,
                cat.id,
                cat.name,
                c.recurrent,
                c.paid,
                c.paymentDate,
                mb.referenceYear,
                mb.referenceMonth
            ) FROM Cost c
            JOIN c.monthlyBalance mb
            LEFT JOIN c.costDescription d
            LEFT JOIN d.costCategory cat
            WHERE c.user.id = :userId
            AND c.archivedWithContract IS NULL
            AND (
                (c.paymentDate BETWEEN :startDate AND :endDate)
                OR (c.paymentDate IS NULL AND mb.referenceYear = :year AND mb.referenceMonth = :month)
            )
            ORDER BY c.amount DESC
            """)
    List<CostOutputDTO> findAllCostByPaymentYearMonth(
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT c FROM Cost c
            WHERE c.monthlyBalance.referenceMonth = :month
            AND c.monthlyBalance.referenceYear = :year
            AND c.recurrent IS TRUE
            AND c.user.id = :userId
            AND c.archivedWithContract IS NULL
            """)
    List<Cost> findAllRecurrentCostByYearMonth(
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT c FROM Cost c
            WHERE c.monthlyBalance.referenceMonth = :month
            AND c.monthlyBalance.referenceYear = :year
            AND c.user.id = :userId
            AND c.archivedWithContract IS NULL
            """)
    List<Cost> findAllCostEntitiesByYearMonth(
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT c FROM Cost c
            WHERE c.monthlyBalance.referenceMonth = :month
            AND c.monthlyBalance.referenceYear = :year
            AND c.calculationType = pedro.cost.control.domain.cost.enums.CostCalculationType.PERCENTAGE
            AND c.user.id = :userId
            AND c.archivedWithContract IS NULL
            """)
    List<Cost> findAllPercentageCostByYearMonth(
            @Param("year") Integer year,
            @Param("month") Integer month,
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT DISTINCT (c.monthlyBalance.referenceYear * 100 + c.monthlyBalance.referenceMonth) FROM Cost c
            WHERE c.user.id = :userId
            AND c.archivedWithContract IS NULL
            AND c.calculationType = :calculationType
            AND LOWER(TRIM(c.description)) = :normalizedDescription
            """)
    List<Integer> findYearMonthKeysWithEquivalentCost(
            @Param("calculationType") CostCalculationType calculationType,
            @Param("normalizedDescription") String normalizedDescription,
            @Param("userId") Long userId
    );

    @Query(value = """
            SELECT c FROM Cost c
            WHERE c.user.id = :userId
            AND c.archivedWithContract IS NULL
            """)
    List<Cost> findAllVisibleByUserId(@Param("userId") Long userId);

    @Query(value = """
            SELECT c FROM Cost c
            WHERE c.archivedWithContract.id = :contractId
            """)
    List<Cost> findAllArchivedWithContractId(@Param("contractId") Long contractId);

    @Transactional
    @Modifying
    @Query("""
        DELETE FROM Cost c
        WHERE c.id = :costId AND c.user.id = :userId
    """)
    int deleteCostByIdAndUserId(@Param("costId") Long costId, @Param("userId") Long userId);

    @Query(value = """
        SELECT c FROM Cost c
        WHERE c.id = :costId
        AND c.user.id = :userId
        AND c.archivedWithContract IS NULL
    """)
    Optional<Cost> findCostByIdAndUserId(@Param("costId") Long costId, @Param("userId") Long userId);

    @Query(value = """
        SELECT new pedro.cost.control.domain.cost.analytics.dtos.CostCategoryAggregate(
            mb.referenceYear,
            mb.referenceMonth,
            d.id,
            d.name,
            c.paid,
            c.recurrent,
            SUM(c.amount),
            COUNT(c.id)
        ) FROM Cost c
        JOIN c.monthlyBalance mb
        LEFT JOIN c.costDescription d
        WHERE c.user.id = :userId
        AND c.archivedWithContract IS NULL
        AND (mb.referenceYear * 100 + mb.referenceMonth) BETWEEN :startKey AND :endKey
        GROUP BY mb.referenceYear, mb.referenceMonth, d.id, d.name, c.paid, c.recurrent
    """)
    List<CostCategoryAggregate> findCategoryAggregatesByPeriod(
            @Param("startKey") Integer startKey,
            @Param("endKey") Integer endKey,
            @Param("userId") Long userId
    );

    @Query(value = """
        SELECT new pedro.cost.control.domain.cost.category.dtos.CategoryPeriodAggregate(
            mb.referenceYear,
            mb.referenceMonth,
            cat.id,
            cat.name,
            d.id,
            d.name,
            c.paid,
            c.recurrent,
            SUM(c.amount),
            COUNT(c.id)
        ) FROM Cost c
        JOIN c.monthlyBalance mb
        LEFT JOIN c.costDescription d
        LEFT JOIN d.costCategory cat
        WHERE c.user.id = :userId
        AND c.archivedWithContract IS NULL
        AND (mb.referenceYear * 100 + mb.referenceMonth) BETWEEN :startKey AND :endKey
        GROUP BY mb.referenceYear, mb.referenceMonth, cat.id, cat.name, d.id, d.name, c.paid, c.recurrent
    """)
    List<CategoryPeriodAggregate> findCostCategoryAggregatesByPeriod(
            @Param("startKey") Integer startKey,
            @Param("endKey") Integer endKey,
            @Param("userId") Long userId
    );
}
