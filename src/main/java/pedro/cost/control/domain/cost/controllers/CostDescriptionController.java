package pedro.cost.control.domain.cost.controllers;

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
import pedro.cost.control.domain.cost.category.dtos.AssignCostCategoryInputDTO;
import pedro.cost.control.domain.cost.dtos.CostDescriptionInputDTO;
import pedro.cost.control.domain.cost.dtos.CostDescriptionOutputDTO;
import pedro.cost.control.domain.cost.services.CostDescriptionService;
import pedro.cost.control.security.CustomUserDetails;

import java.util.List;

@RestController
@RequestMapping("/api/v2/cost-description")
@RequiredArgsConstructor
public class CostDescriptionController {
    private final CostDescriptionService costDescriptionService;

    @GetMapping
    public ResponseEntity<List<CostDescriptionOutputDTO>> list(
            @RequestParam(name = "search", required = false) String search,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costDescriptionService.list(userDetails.getId(), search));
    }

    /**
     * 201 quando a descrição é nova; 200 com a existente quando já havia uma equivalente.
     */
    @PostMapping
    public ResponseEntity<CostDescriptionOutputDTO> create(
            @Valid @RequestBody CostDescriptionInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        CostDescriptionService.CreationResult result = costDescriptionService.create(input.getName(), userDetails.getUser());

        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.description());
    }

    @PutMapping
    public ResponseEntity<CostDescriptionOutputDTO> rename(
            @RequestParam(name = "id") Long id,
            @Valid @RequestBody CostDescriptionInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costDescriptionService.rename(id, input.getName(), userDetails.getId()));
    }

    @PutMapping("/category")
    public ResponseEntity<CostDescriptionOutputDTO> assignCategory(
            @RequestParam(name = "id") Long id,
            @Valid @RequestBody AssignCostCategoryInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costDescriptionService.assignCategory(
                id, input.getCostCategoryId(), input.getCategoryName(), userDetails.getUser()));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(
            @RequestParam(name = "id") Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        costDescriptionService.delete(id, userDetails.getId());

        return ResponseEntity.noContent().build();
    }
}
