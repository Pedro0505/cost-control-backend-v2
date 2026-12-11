package pedro.cost.control.domain.cost.export.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.cost.export.dtos.CostExportPreviewOutputDTO;
import pedro.cost.control.domain.cost.export.dtos.CostExportResultOutputDTO;
import pedro.cost.control.domain.cost.export.dtos.ExportCostInputDTO;
import pedro.cost.control.domain.cost.export.services.CostExportService;
import pedro.cost.control.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v2/cost/export")
@RequiredArgsConstructor
public class CostExportController {
    private final CostExportService costExportService;

    @GetMapping("/preview")
    public ResponseEntity<CostExportPreviewOutputDTO> preview(
            @RequestParam(name = "costId") Long costId,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.ok(costExportService.preview(costId, userDetails.getId()));
    }

    @PostMapping
    public ResponseEntity<CostExportResultOutputDTO> export(
            @Valid @RequestBody ExportCostInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(costExportService.export(input, userDetails.getId()));
    }
}
