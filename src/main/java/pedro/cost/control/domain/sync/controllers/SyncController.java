package pedro.cost.control.domain.sync.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.sync.dtos.SyncImportInputDTO;
import pedro.cost.control.domain.sync.dtos.SyncImportResultOutputDTO;
import pedro.cost.control.domain.sync.dtos.SyncPackageDTO;
import pedro.cost.control.domain.sync.services.SyncExportService;
import pedro.cost.control.domain.sync.services.SyncImportService;
import pedro.cost.control.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v2/sync")
@RequiredArgsConstructor
public class SyncController {

    private final SyncExportService syncExportService;
    private final SyncImportService syncImportService;

    @GetMapping("/export")
    public ResponseEntity<SyncPackageDTO> export(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(syncExportService.export(userDetails.getId()));
    }

    @PostMapping("/import")
    public ResponseEntity<SyncImportResultOutputDTO> importPackage(
            @Valid @RequestBody SyncImportInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(syncImportService.importPackage(input, userDetails.getUser()));
    }
}
