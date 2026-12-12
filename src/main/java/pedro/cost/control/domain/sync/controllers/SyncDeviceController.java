package pedro.cost.control.domain.sync.controllers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.sync.dtos.SyncDeviceCreatedOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncDeviceInputDTO;
import pedro.cost.control.domain.sync.dtos.SyncDeviceOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncNetworkOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncPingOutputDTO;
import pedro.cost.control.domain.sync.services.SyncDeviceService;
import pedro.cost.control.domain.sync.services.SyncNetworkService;
import pedro.cost.control.security.CustomUserDetails;
import pedro.cost.control.security.SyncDeviceDetails;

import java.util.List;

@RestController
@RequestMapping("/api/v2/sync")
@RequiredArgsConstructor
public class SyncDeviceController {

    private final SyncDeviceService syncDeviceService;
    private final SyncNetworkService syncNetworkService;

    @GetMapping("/devices")
    public ResponseEntity<List<SyncDeviceOutputDTO>> list(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(syncDeviceService.list(userDetails.getId()));
    }

    @PostMapping("/devices")
    public ResponseEntity<SyncDeviceCreatedOutputDTO> create(
            @Valid @RequestBody SyncDeviceInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.status(HttpStatus.CREATED).body(syncDeviceService.create(input.name(), userDetails.getUser()));
    }

    @DeleteMapping("/devices/{id}")
    public ResponseEntity<Void> revoke(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        syncDeviceService.revoke(id, userDetails.getId());

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/network")
    public ResponseEntity<SyncNetworkOutputDTO> network(HttpServletRequest request) {
        return ResponseEntity.ok(new SyncNetworkOutputDTO(syncNetworkService.localAddresses(), request.getLocalPort(), "/api/v2"));
    }

    @GetMapping("/ping")
    public ResponseEntity<SyncPingOutputDTO> ping(Authentication authentication) {
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        String deviceName = authentication.getDetails() instanceof SyncDeviceDetails device ? device.deviceName() : null;

        return ResponseEntity.ok(new SyncPingOutputDTO(userDetails.getUser().getUsername(), deviceName));
    }
}
