package pedro.cost.control.domain.cost.share.controllers;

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
import pedro.cost.control.domain.cost.share.dtos.CostSharePersonInputDTO;
import pedro.cost.control.domain.cost.share.dtos.CostSharePersonOutputDTO;
import pedro.cost.control.domain.cost.share.services.CostSharePersonService;
import pedro.cost.control.security.CustomUserDetails;

import java.util.List;

@RestController
@RequestMapping("/api/v2/cost-share-person")
@RequiredArgsConstructor
public class CostSharePersonController {
    private final CostSharePersonService costSharePersonService;

    @GetMapping
    public ResponseEntity<List<CostSharePersonOutputDTO>> list(
            @RequestParam(name = "search", required = false) String search,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costSharePersonService.list(userDetails.getId(), search));
    }

    /**
     * 201 quando a pessoa é nova; 200 com a existente quando já havia uma equivalente.
     */
    @PostMapping
    public ResponseEntity<CostSharePersonOutputDTO> create(
            @Valid @RequestBody CostSharePersonInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        CostSharePersonService.CreationResult result = costSharePersonService.create(input.getName(), userDetails.getUser());

        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.person());
    }

    @PutMapping
    public ResponseEntity<CostSharePersonOutputDTO> rename(
            @RequestParam(name = "id") Long id,
            @Valid @RequestBody CostSharePersonInputDTO input,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(costSharePersonService.rename(id, input.getName(), userDetails.getId()));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(
            @RequestParam(name = "id") Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        costSharePersonService.delete(id, userDetails.getId());

        return ResponseEntity.noContent().build();
    }
}
