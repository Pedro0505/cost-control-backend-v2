package pedro.cost.control.domain.sync.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.sync.dtos.SyncInboxOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;
import pedro.cost.control.domain.sync.services.SyncInboxService;
import pedro.cost.control.security.CustomUserDetails;
import pedro.cost.control.security.SyncDeviceDetails;

@RestController
@RequestMapping("/api/v2/sync/inbox")
@RequiredArgsConstructor
public class SyncInboxController {

    private final SyncInboxService syncInboxService;

    @PostMapping
    public ResponseEntity<SyncInboxOutputDTO> receive(@Valid @RequestBody SyncPackageDTO data, Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String deviceName = authentication.getDetails() instanceof SyncDeviceDetails device ? device.deviceName() : "Celular";
        SyncInboxOutputDTO entry = syncInboxService.receive(userDetails.getId(), deviceName, data);

        return ResponseEntity.ok(new SyncInboxOutputDTO(entry.deviceName(), entry.receivedAt(), null));
    }

    @GetMapping
    public ResponseEntity<SyncInboxOutputDTO> pending(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return syncInboxService.pending(userDetails.getId())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @DeleteMapping
    public ResponseEntity<Void> clear(@AuthenticationPrincipal CustomUserDetails userDetails) {
        syncInboxService.clear(userDetails.getId());

        return ResponseEntity.noContent().build();
    }
}
