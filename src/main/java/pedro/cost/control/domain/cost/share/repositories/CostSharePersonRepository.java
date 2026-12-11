package pedro.cost.control.domain.cost.share.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pedro.cost.control.domain.cost.share.dtos.CostSharePersonOutputDTO;
import pedro.cost.control.domain.cost.share.entities.CostSharePerson;

import java.util.List;
import java.util.Optional;

public interface CostSharePersonRepository extends JpaRepository<CostSharePerson, Long> {

    @Query("""
            SELECT new pedro.cost.control.domain.cost.share.dtos.CostSharePersonOutputDTO(
                p.id,
                p.name,
                COUNT(s.id)
            ) FROM CostSharePerson p
            LEFT JOIN CostShare s ON s.person = p
            WHERE p.user.id = :userId
            AND (:search IS NULL OR p.normalizedName LIKE CONCAT('%', :search, '%'))
            GROUP BY p.id, p.name
            ORDER BY COUNT(s.id) DESC, p.name ASC
            """)
    List<CostSharePersonOutputDTO> findAllWithUsageByUserId(@Param("userId") Long userId,
                                                            @Param("search") String search);

    Optional<CostSharePerson> findByIdAndUserId(Long id, Long userId);

    Optional<CostSharePerson> findByUserIdAndNormalizedName(Long userId, String normalizedName);

    @Query("SELECT COUNT(s) FROM CostShare s WHERE s.person.id = :personId")
    long countSharesUsing(@Param("personId") Long personId);
}
