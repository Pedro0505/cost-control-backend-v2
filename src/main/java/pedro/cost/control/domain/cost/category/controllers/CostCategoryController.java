package pedro.cost.control.domain.cost.category.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.domain.cost.category.dtos.CategoryPeriodAnalyticsOutputDTO;
import pedro.cost.control.domain.cost.category.dtos.CostCategoryInputDTO;
import pedro.cost.control.domain.cost.category.dtos.CostCategoryOutputDTO;
import pedro.cost.control.domain.cost.category.services.CategoryPeriodAnalyticsService;
import pedro.cost.control.domain.cost.category.services.CostCategoryService;
import pedro.cost.control.security.CustomUserDetails;

import java.util.List;

@RestController
@RequestMapping("/api/v2/cost-category")
@RequiredArgsConstructor
public class CostCategoryController {
    private final CostCategoryService costCategoryService;
    private final CategoryPeriodAnalyticsService categoryPeriodAnalyticsService;

    @GetMapping
    public ResponseEntity<List<CostCategoryOutputDTO>> list(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costCategoryService.list(userDetails.getId()));
    }

    @PostMapping
    public ResponseEntity<CostCategoryOutputDTO> create(
            @Valid @RequestBody CostCategoryInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        CostCategoryService.CreationResult result = costCategoryService.create(input.getName(), userDetails.getUser());

        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.category());
    }

    @PutMapping
    public ResponseEntity<CostCategoryOutputDTO> rename(
            @RequestParam(name = "id") Long id,
            @Valid @RequestBody CostCategoryInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costCategoryService.rename(id, input.getName(), userDetails.getId()));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(
            @RequestParam(name = "id") Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        costCategoryService.delete(id, userDetails.getId());

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/analytics")
    public ResponseEntity<CategoryPeriodAnalyticsOutputDTO> analytics(
            @RequestParam(name = "startYear") Integer startYear,
            @RequestParam(name = "startMonth") Integer startMonth,
            @RequestParam(name = "endYear") Integer endYear,
            @RequestParam(name = "endMonth") Integer endMonth,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(categoryPeriodAnalyticsService.getPeriodAnalytics(
                startYear, startMonth, endYear, endMonth, userDetails.getId()));
    }
}
