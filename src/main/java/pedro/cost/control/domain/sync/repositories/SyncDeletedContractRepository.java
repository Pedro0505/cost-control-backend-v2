package pedro.cost.control.domain.sync.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import pedro.cost.control.domain.sync.entities.SyncDeletedContract;

import java.util.List;
import java.util.Optional;

@Repository
public interface SyncDeletedContractRepository extends JpaRepository<SyncDeletedContract, Long> {

    Optional<SyncDeletedContract> findByUserIdAndContractKey(Long userId, String contractKey);

    List<SyncDeletedContract> findAllByUserIdOrderByContractKey(Long userId);
}
