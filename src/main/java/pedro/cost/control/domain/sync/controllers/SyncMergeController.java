package pedro.cost.control.domain.sync.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.sync.dtos.SyncImportResultOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncMergeInputDTO;
import pedro.cost.control.domain.sync.dtos.SyncPendingMergeOutputDTO;
import pedro.cost.control.domain.sync.services.SyncImportService;
import pedro.cost.control.domain.sync.services.SyncPendingMergeService;
import pedro.cost.control.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v2/sync/merge")
@RequiredArgsConstructor
public class SyncMergeController {

    private final SyncImportService syncImportService;
    private final SyncPendingMergeService syncPendingMergeService;

    @PostMapping
    public ResponseEntity<SyncImportResultOutputDTO> merge(
            @Valid @RequestBody SyncMergeInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(syncImportService.merge(input, userDetails.getUser()));
    }

    @GetMapping
    public ResponseEntity<SyncPendingMergeOutputDTO> pending(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return syncPendingMergeService.pending(userDetails.getId())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @DeleteMapping
    public ResponseEntity<Void> clear(@AuthenticationPrincipal CustomUserDetails userDetails) {
        syncPendingMergeService.clear(userDetails.getId());

        return ResponseEntity.noContent().build();
    }
}
