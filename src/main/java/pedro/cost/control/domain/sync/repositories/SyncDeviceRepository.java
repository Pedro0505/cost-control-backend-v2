package pedro.cost.control.domain.sync.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import pedro.cost.control.domain.sync.entities.SyncDevice;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SyncDeviceRepository extends JpaRepository<SyncDevice, Long> {

    @Query("SELECT d FROM SyncDevice d JOIN FETCH d.user WHERE d.tokenHash = :tokenHash")
    Optional<SyncDevice> findByTokenHashWithUser(@Param("tokenHash") String tokenHash);

    List<SyncDevice> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<SyncDevice> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE SyncDevice d SET d.lastSeenAt = :seenAt WHERE d.id = :id")
    void touch(@Param("id") Long id, @Param("seenAt") LocalDateTime seenAt);
}
