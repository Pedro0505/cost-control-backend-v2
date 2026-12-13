package pedro.cost.control.domain.sync.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.config.exceptions.NotFoundException;
import pedro.cost.control.domain.sync.dtos.SyncBackupOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SyncBackupService {

    public enum Reason { IMPORT, RESTORE }

    public record StoredBackup(LocalDateTime createdAt, SyncPackageDTO data) {}

    private record StoredPayload(LocalDateTime createdAt, String payload) {}

    private static final int KEEP = 5;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final SyncExportService syncExportService;

    @Transactional
    public void create(Reason reason, Long userId) {
        SyncPackageDTO data = syncExportService.export(userId);
        jdbcTemplate.update(
                "insert into sync_backup (user_id, created_at, reason, month_count, contract_count, payload) values (?, ?, ?, ?, ?, ?)",
                userId,
                Timestamp.valueOf(LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS)),
                reason.name(),
                data.months().size(),
                data.contracts().size(),
                write(data)
        );

        list(userId).stream().skip(KEEP)
                .forEach(old -> jdbcTemplate.update("delete from sync_backup where id = ?", old.id()));
    }

    @Transactional(readOnly = true)
    public List<SyncBackupOutputDTO> list(Long userId) {
        return jdbcTemplate.query(
                "select id, created_at, reason, month_count, contract_count from sync_backup where user_id = ? order by id desc",
                (rs, row) -> new SyncBackupOutputDTO(
                        rs.getLong("id"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getString("reason"),
                        rs.getInt("month_count"),
                        rs.getInt("contract_count")
                ),
                userId
        );
    }

    @Transactional(readOnly = true)
    public StoredBackup load(Long id, Long userId) {
        StoredPayload stored = jdbcTemplate.query(
                        "select created_at, payload from sync_backup where id = ? and user_id = ?",
                        (rs, row) -> new StoredPayload(rs.getTimestamp("created_at").toLocalDateTime(), rs.getString("payload")),
                        id, userId
                ).stream()
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Cópia de segurança não encontrada"));

        return new StoredBackup(stored.createdAt(), read(stored.payload()));
    }

    private String write(SyncPackageDTO data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private SyncPackageDTO read(String payload) {
        try {
            return objectMapper.readValue(payload, SyncPackageDTO.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
