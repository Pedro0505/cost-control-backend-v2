package pedro.cost.control.domain.income.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pedro.cost.control.common.YearMonthAmount;
import pedro.cost.control.domain.income.dtos.IncomeOutputDTO;
import pedro.cost.control.domain.income.entities.Income;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface IncomeRepository extends JpaRepository<Income, Long>  {
    @Query("""
        SELECT SUM(i.amount)
        FROM Income i
        LEFT JOIN i.employmentContract ec
        WHERE YEAR(i.referenceDate) = :year
          AND MONTH(i.referenceDate) = :month
          AND i.user.id = :userId
          AND ec.deletedAt IS NULL
    """)
    Optional<BigDecimal> sumAmountByMonth(
            @Param("year") int year,
            @Param("month") int month,
            @Param("userId") Long userId
    );

    @Query(value = """
        SELECT new pedro.cost.control.domain.income.dtos.IncomeOutputDTO(
            i.id,
            i.amount,
            i.description,
            i.referenceDate,
            ec.contractType,
            pmw.businessDays
        )
        FROM Income i
        LEFT JOIN i.employmentContract ec
        LEFT JOIN PjMonthlyWork pmw
            ON pmw.employmentContract.id = ec.id
            AND pmw.referenceMonth = MONTH(i.referenceDate)
            AND pmw.referenceYear = YEAR(i.referenceDate)
        WHERE i.user.id = :userId
        AND ec.deletedAt IS NULL
        ORDER BY i.referenceDate DESC
    """,
    countQuery = """
        SELECT COUNT(i) FROM Income i
        LEFT JOIN i.employmentContract ec
        WHERE i.user.id = :userId
        AND ec.deletedAt IS NULL
    """)
    Page<IncomeOutputDTO> findAllByUserId(@Param("userId") Long userId, PageRequest pageable);

    @Query("""
        SELECT new pedro.cost.control.domain.income.dtos.IncomeOutputDTO(
            i.id,
            i.amount,
            i.description,
            i.referenceDate,
            ec.contractType,
            pmw.businessDays
        )
        FROM Income i
        LEFT JOIN i.employmentContract ec
        LEFT JOIN PjMonthlyWork pmw
            ON pmw.employmentContract.id = ec.id
            AND pmw.referenceMonth = MONTH(i.referenceDate)
            AND pmw.referenceYear = YEAR(i.referenceDate)
        WHERE i.id = :id
        AND i.user.id = :userId
        AND ec.deletedAt IS NULL
    """)
    Optional<IncomeOutputDTO> findOutputByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    @Query("""
        SELECT i FROM Income i
        LEFT JOIN i.employmentContract ec
        WHERE i.user.id = :userId
        AND i.id = :id
        AND ec.deletedAt IS NULL
    """)
    Optional<Income> findIncomeByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    @Query("""
        SELECT i FROM Income i
        WHERE i.employmentContract.id = :contractId
    """)
    List<Income> findAllByEmploymentContractId(@Param("contractId") Long contractId);

    @Query("""
        SELECT new pedro.cost.control.common.YearMonthAmount(
            YEAR(i.referenceDate),
            MONTH(i.referenceDate),
            SUM(i.amount)
        )
        FROM Income i
        LEFT JOIN i.employmentContract ec
        WHERE i.user.id = :userId
          AND ec.deletedAt IS NULL
          AND (YEAR(i.referenceDate) * 100 + MONTH(i.referenceDate)) BETWEEN :startKey AND :endKey
        GROUP BY YEAR(i.referenceDate), MONTH(i.referenceDate)
    """)
    List<YearMonthAmount> sumAmountGroupedByMonth(
            @Param("startKey") Integer startKey,
            @Param("endKey") Integer endKey,
            @Param("userId") Long userId
    );

    @Query("""
        SELECT i FROM Income i
        LEFT JOIN i.employmentContract ec
        WHERE i.user.id = :userId
        AND ec.deletedAt IS NULL
    """)
    List<Income> findAllVisibleByUserId(@Param("userId") Long userId);

    @Query("""
        SELECT i FROM Income i
        LEFT JOIN i.employmentContract ec
        WHERE i.user.id = :userId
        AND i.monthlyBalance.referenceYear = :year
        AND i.monthlyBalance.referenceMonth = :month
        AND ec.deletedAt IS NULL
    """)
    List<Income> findAllVisibleByUserIdAndYearMonth(
            @Param("userId") Long userId,
            @Param("year") Integer year,
            @Param("month") Integer month
    );
}
