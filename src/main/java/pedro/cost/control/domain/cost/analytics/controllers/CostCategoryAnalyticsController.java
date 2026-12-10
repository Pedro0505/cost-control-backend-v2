package pedro.cost.control.domain.cost.analytics.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryBreakdownOutputDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryComparisonOutputDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryEvolutionOutputDTO;
import pedro.cost.control.domain.cost.analytics.dtos.CategoryHistoryOutputDTO;
import pedro.cost.control.domain.cost.analytics.services.CostCategoryAnalyticsService;
import pedro.cost.control.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v2/cost-analytics")
@RequiredArgsConstructor
public class CostCategoryAnalyticsController {
    private final CostCategoryAnalyticsService analyticsService;

    /** Distribuição dos custos de um mês por categoria (donut / barras pago x pendente / % da renda). */
    @GetMapping("/by-category")
    public ResponseEntity<CategoryBreakdownOutputDTO> getBreakdown(
            @RequestParam(name = "year") Integer year,
            @RequestParam(name = "month") Integer month,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(analyticsService.getBreakdown(year, month, userDetails.getId()));
    }

    /** Evolução mensal das top categorias + "Outros", com renda do mês (barras empilhadas + linha). */
    @GetMapping("/evolution")
    public ResponseEntity<CategoryEvolutionOutputDTO> getEvolution(
            @RequestParam(name = "startYear", required = false) Integer startYear,
            @RequestParam(name = "startMonth", required = false) Integer startMonth,
            @RequestParam(name = "endYear", required = false) Integer endYear,
            @RequestParam(name = "endMonth", required = false) Integer endMonth,
            @RequestParam(name = "top", required = false) Integer top,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(analyticsService.getEvolution(startYear, startMonth, endYear, endMonth, top, userDetails.getId()));
    }

    /** Variação por categoria entre um mês e um mês base (padrão: mês anterior). */
    @GetMapping("/comparison")
    public ResponseEntity<CategoryComparisonOutputDTO> getComparison(
            @RequestParam(name = "year") Integer year,
            @RequestParam(name = "month") Integer month,
            @RequestParam(name = "baseYear", required = false) Integer baseYear,
            @RequestParam(name = "baseMonth", required = false) Integer baseMonth,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(analyticsService.getComparison(year, month, baseYear, baseMonth, userDetails.getId()));
    }

    /** Histórico de uma categoria no período (drill-down). */
    @GetMapping("/category/{costDescriptionId}/history")
    public ResponseEntity<CategoryHistoryOutputDTO> getCategoryHistory(
            @PathVariable(name = "costDescriptionId") Long costDescriptionId,
            @RequestParam(name = "startYear", required = false) Integer startYear,
            @RequestParam(name = "startMonth", required = false) Integer startMonth,
            @RequestParam(name = "endYear", required = false) Integer endYear,
            @RequestParam(name = "endMonth", required = false) Integer endMonth,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(analyticsService.getCategoryHistory(
                costDescriptionId, startYear, startMonth, endYear, endMonth, userDetails.getId()));
    }
}
