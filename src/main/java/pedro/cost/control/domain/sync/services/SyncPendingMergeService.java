package pedro.cost.control.domain.sync.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.domain.sync.dtos.SyncImportInputDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;
import pedro.cost.control.domain.sync.dtos.SyncPendingMergeOutputDTO;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SyncPendingMergeService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Transactional
    public void store(Long userId, SyncPackageDTO base, SyncImportInputDTO input) {
        LocalDateTime createdAt = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        clear(userId);
        jdbcTemplate.update(
                "insert into sync_pending_merge (user_id, created_at, payload) values (?, ?, ?)",
                userId,
                Timestamp.valueOf(createdAt),
                write(new SyncPendingMergeOutputDTO(createdAt, base, input))
        );
    }

    @Transactional(readOnly = true)
    public Optional<SyncPendingMergeOutputDTO> pending(Long userId) {
        return jdbcTemplate.queryForList("select payload from sync_pending_merge where user_id = ?", String.class, userId).stream()
                .findFirst()
                .map(this::read);
    }

    @Transactional
    public void clear(Long userId) {
        jdbcTemplate.update("delete from sync_pending_merge where user_id = ?", userId);
    }

    private String write(SyncPendingMergeOutputDTO merge) {
        try {
            return objectMapper.writeValueAsString(merge);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private SyncPendingMergeOutputDTO read(String payload) {
        try {
            return objectMapper.readValue(payload, SyncPendingMergeOutputDTO.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
