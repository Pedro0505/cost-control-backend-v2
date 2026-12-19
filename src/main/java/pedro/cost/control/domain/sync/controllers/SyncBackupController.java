package pedro.cost.control.domain.sync.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.sync.dtos.SyncBackupDetailsOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncBackupOutputDTO;
import pedro.cost.control.domain.sync.services.SyncBackupService;
import pedro.cost.control.domain.sync.services.SyncImportService;
import pedro.cost.control.security.CustomUserDetails;

import java.util.List;

@RestController
@RequestMapping("/api/v2/sync/backups")
@RequiredArgsConstructor
public class SyncBackupController {

    private final SyncBackupService syncBackupService;
    private final SyncImportService syncImportService;

    @GetMapping
    public ResponseEntity<List<SyncBackupOutputDTO>> list(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(syncBackupService.list(userDetails.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SyncBackupDetailsOutputDTO> details(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(syncBackupService.details(id, userDetails.getId()));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<Void> restore(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        syncImportService.restoreBackup(id, userDetails.getUser());

        return ResponseEntity.noContent().build();
    }
}
