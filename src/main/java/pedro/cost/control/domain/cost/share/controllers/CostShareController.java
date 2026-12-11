package pedro.cost.control.domain.cost.share.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.cost.share.dtos.CostShareOutputDTO;
import pedro.cost.control.domain.cost.share.dtos.MonthReceivablesOutputDTO;
import pedro.cost.control.domain.cost.share.services.CostShareService;
import pedro.cost.control.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v2/cost-share")
@RequiredArgsConstructor
public class CostShareController {
    private final CostShareService costShareService;

    /** Quanto o usuário pagou no mês, quanto é dele e quanto cada pessoa deve devolver. */
    @GetMapping("/receivables")
    public ResponseEntity<MonthReceivablesOutputDTO> receivables(
            @RequestParam(name = "year") Integer year,
            @RequestParam(name = "month") Integer month,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costShareService.getMonthReceivables(year, month, userDetails.getId()));
    }

    /** Marca (ou desmarca) que a pessoa já devolveu a parte dela em um custo. */
    @PatchMapping("/reimbursed")
    public ResponseEntity<CostShareOutputDTO> setReimbursed(
            @RequestParam(name = "id") Long id,
            @RequestParam(name = "reimbursed") Boolean reimbursed,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costShareService.setReimbursed(id, reimbursed, userDetails.getId()));
    }
}
