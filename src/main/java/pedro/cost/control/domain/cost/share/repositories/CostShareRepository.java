package pedro.cost.control.domain.cost.share.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pedro.cost.control.domain.cost.analytics.dtos.CostShareCategoryAggregate;
import pedro.cost.control.domain.cost.share.dtos.CostShareOutputDTO;
import pedro.cost.control.domain.cost.share.entities.CostShare;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CostShareRepository extends JpaRepository<CostShare, Long> {

    @Query("""
            SELECT new pedro.cost.control.domain.cost.share.dtos.CostShareOutputDTO(
                s.id,
                s.cost.id,
                s.person.id,
                s.person.name,
                s.amount,
                s.reimbursed
            ) FROM CostShare s
            WHERE s.cost.id IN :costIds
            ORDER BY s.person.name ASC
            """)
    List<CostShareOutputDTO> findAllOutputByCostIds(@Param("costIds") Collection<Long> costIds);

    @Query("""
            SELECT s FROM CostShare s
            WHERE s.id = :shareId
            AND s.cost.user.id = :userId
            AND s.cost.archivedWithContract IS NULL
            """)
    Optional<CostShare> findByIdAndUserId(@Param("shareId") Long shareId, @Param("userId") Long userId);

    @Query("""
            SELECT new pedro.cost.control.domain.cost.analytics.dtos.CostShareCategoryAggregate(
                mb.referenceYear,
                mb.referenceMonth,
                d.id,
                c.paid,
                c.recurrent,
                SUM(s.amount)
            ) FROM CostShare s
            JOIN s.cost c
            JOIN c.monthlyBalance mb
            LEFT JOIN c.costDescription d
            WHERE c.user.id = :userId
            AND c.archivedWithContract IS NULL
            AND (mb.referenceYear * 100 + mb.referenceMonth) BETWEEN :startKey AND :endKey
            GROUP BY mb.referenceYear, mb.referenceMonth, d.id, c.paid, c.recurrent
            """)
    List<CostShareCategoryAggregate> findCategoryShareAggregatesByPeriod(
            @Param("startKey") Integer startKey,
            @Param("endKey") Integer endKey,
            @Param("userId") Long userId
    );
}
