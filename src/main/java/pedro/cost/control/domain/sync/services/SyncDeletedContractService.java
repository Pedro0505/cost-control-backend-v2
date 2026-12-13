package pedro.cost.control.domain.sync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.domain.sync.dtos.SyncDeletedContractDTO;
import pedro.cost.control.domain.sync.entities.SyncDeletedContract;
import pedro.cost.control.domain.sync.repositories.SyncDeletedContractRepository;
import pedro.cost.control.domain.user.entities.User;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SyncDeletedContractService {

    private final SyncDeletedContractRepository syncDeletedContractRepository;

    @Transactional(readOnly = true)
    public List<SyncDeletedContractDTO> list(Long userId) {
        return syncDeletedContractRepository.findAllByUserIdOrderByContractKey(userId).stream()
                .map(entry -> new SyncDeletedContractDTO(entry.getContractKey(), entry.getReplacedBy()))
                .toList();
    }

    @Transactional
    public void recordDeletion(String key, User user) {
        record(key, null, user);
    }

    @Transactional
    public void recordRename(String from, String to, User user) {
        if (from.equals(to)) return;

        record(from, to, user);
        clear(to, user.getId());
    }

    @Transactional
    public void clear(String key, Long userId) {
        syncDeletedContractRepository.findByUserIdAndContractKey(userId, key)
                .ifPresent(syncDeletedContractRepository::delete);
    }

    @Transactional
    public void replaceAll(List<SyncDeletedContractDTO> entries, User user) {
        syncDeletedContractRepository.deleteAll(syncDeletedContractRepository.findAllByUserIdOrderByContractKey(user.getId()));
        syncDeletedContractRepository.flush();

        if (entries != null) {
            entries.forEach(entry -> record(entry.key(), entry.replacedBy(), user));
        }
    }

    private void record(String key, String replacedBy, User user) {
        SyncDeletedContract entry = syncDeletedContractRepository.findByUserIdAndContractKey(user.getId(), key)
                .orElseGet(() -> SyncDeletedContract.builder().contractKey(key).user(user).build());
        entry.setReplacedBy(replacedBy);
        syncDeletedContractRepository.save(entry);
    }
}
