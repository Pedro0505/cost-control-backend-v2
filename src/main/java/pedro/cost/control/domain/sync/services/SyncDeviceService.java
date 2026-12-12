package pedro.cost.control.domain.sync.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pedro.cost.control.config.exceptions.NotFoundException;
import pedro.cost.control.domain.sync.dtos.SyncDeviceCreatedOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncDeviceOutputDTO;
import pedro.cost.control.domain.sync.entities.SyncDevice;
import pedro.cost.control.domain.sync.repositories.SyncDeviceRepository;
import pedro.cost.control.domain.user.entities.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SyncDeviceService {

    private static final String TOKEN_PREFIX = "ccd_";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SyncDeviceRepository syncDeviceRepository;

    public static boolean isDeviceToken(String token) {
        return token != null && token.startsWith(TOKEN_PREFIX);
    }

    @Transactional
    public SyncDeviceCreatedOutputDTO create(String name, User user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        SyncDevice device = syncDeviceRepository.save(SyncDevice.builder()
                .name(name.trim())
                .tokenHash(hash(token))
                .createdAt(LocalDateTime.now())
                .user(user)
                .build());

        return new SyncDeviceCreatedOutputDTO(toOutput(device), token);
    }

    @Transactional(readOnly = true)
    public List<SyncDeviceOutputDTO> list(Long userId) {
        return syncDeviceRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toOutput).toList();
    }

    @Transactional
    public void revoke(Long id, Long userId) {
        SyncDevice device = syncDeviceRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Celular pareado não encontrado"));

        syncDeviceRepository.delete(device);
    }

    @Transactional
    public Optional<SyncDevice> authenticate(String token) {
        Optional<SyncDevice> device = syncDeviceRepository.findByTokenHashWithUser(hash(token));

        device.ifPresent(found -> syncDeviceRepository.touch(found.getId(), LocalDateTime.now()));

        return device;
    }

    private SyncDeviceOutputDTO toOutput(SyncDevice device) {
        return new SyncDeviceOutputDTO(device.getId(), device.getName(), device.getCreatedAt(), device.getLastSeenAt());
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
