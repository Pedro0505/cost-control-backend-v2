package pedro.cost.control.domain.sync.services;

import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.sync.dtos.SyncInboxOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SyncInboxService {

    private final Map<Long, SyncInboxOutputDTO> inbox = new ConcurrentHashMap<>();

    public SyncInboxOutputDTO receive(Long userId, String deviceName, SyncPackageDTO data) {
        if (!SyncKeys.FORMAT.equals(data.format())) {
            throw new BadRequestException("O conteúdo enviado não é um pacote de sincronização");
        }

        if (data.version() > SyncKeys.VERSION) {
            throw new BadRequestException("O app do celular é mais novo que o sistema do computador. Atualize o sistema antes de sincronizar.");
        }

        SyncInboxOutputDTO entry = new SyncInboxOutputDTO(deviceName, LocalDateTime.now(), data);
        inbox.put(userId, entry);

        return entry;
    }

    public Optional<SyncInboxOutputDTO> pending(Long userId) {
        return Optional.ofNullable(inbox.get(userId));
    }

    public void clear(Long userId) {
        inbox.remove(userId);
    }
}
