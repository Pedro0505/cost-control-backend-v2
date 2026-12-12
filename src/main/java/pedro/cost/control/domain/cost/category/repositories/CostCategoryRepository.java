package pedro.cost.control.domain.cost.category.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pedro.cost.control.domain.cost.category.dtos.CostCategoryOutputDTO;
import pedro.cost.control.domain.cost.category.entities.CostCategory;

import java.util.List;
import java.util.Optional;

public interface CostCategoryRepository extends JpaRepository<CostCategory, Long> {

    @Query("""
            SELECT new pedro.cost.control.domain.cost.category.dtos.CostCategoryOutputDTO(
                cat.id,
                cat.name,
                COUNT(DISTINCT d.id),
                COUNT(c.id)
            ) FROM CostCategory cat
            LEFT JOIN CostDescription d ON d.costCategory = cat
            LEFT JOIN Cost c ON c.costDescription = d AND c.archivedWithContract IS NULL
            WHERE cat.user.id = :userId
            GROUP BY cat.id, cat.name
            ORDER BY cat.name ASC
            """)
    List<CostCategoryOutputDTO> findAllWithUsageByUserId(@Param("userId") Long userId);

    Optional<CostCategory> findByIdAndUserId(Long id, Long userId);

    Optional<CostCategory> findByUserIdAndNormalizedName(Long userId, String normalizedName);

    List<CostCategory> findAllByUserId(Long userId);

    @Modifying
    @Query("UPDATE CostDescription d SET d.costCategory = NULL WHERE d.costCategory.id = :categoryId")
    int detachDescriptions(@Param("categoryId") Long categoryId);
}
