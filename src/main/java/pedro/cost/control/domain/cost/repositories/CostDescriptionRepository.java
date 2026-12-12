package pedro.cost.control.domain.cost.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pedro.cost.control.domain.cost.dtos.CostDescriptionOutputDTO;
import pedro.cost.control.domain.cost.entities.CostDescription;

import java.util.List;
import java.util.Optional;

public interface CostDescriptionRepository extends JpaRepository<CostDescription, Long> {

    @Query("""
            SELECT new pedro.cost.control.domain.cost.dtos.CostDescriptionOutputDTO(
                d.id,
                d.name,
                COUNT(c.id),
                cat.id,
                cat.name
            ) FROM CostDescription d
            LEFT JOIN d.costCategory cat
            LEFT JOIN Cost c ON c.costDescription = d
            WHERE d.user.id = :userId
            AND (:search IS NULL OR d.normalizedName LIKE CONCAT('%', :search, '%'))
            GROUP BY d.id, d.name, cat.id, cat.name
            ORDER BY COUNT(c.id) DESC, d.name ASC
            """)
    List<CostDescriptionOutputDTO> findAllWithUsageByUserId(@Param("userId") Long userId,
                                                            @Param("search") String search);

    Optional<CostDescription> findByIdAndUserId(Long id, Long userId);

    List<CostDescription> findAllByUserId(Long userId);

    Optional<CostDescription> findByUserIdAndNormalizedName(Long userId, String normalizedName);

    @Query("SELECT COUNT(c) FROM Cost c WHERE c.costDescription.id = :descriptionId")
    long countCostsUsing(@Param("descriptionId") Long descriptionId);

    @Modifying
    @Query("UPDATE Cost c SET c.description = :name WHERE c.costDescription.id = :descriptionId")
    int renameCostsUsing(@Param("descriptionId") Long descriptionId, @Param("name") String name);
}
