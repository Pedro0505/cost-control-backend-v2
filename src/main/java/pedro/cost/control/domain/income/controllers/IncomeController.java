package pedro.cost.control.domain.income.controllers;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.common.LegacyPageResponse;
import pedro.cost.control.domain.income.dtos.IncomeInputCreateDTO;
import pedro.cost.control.domain.income.dtos.IncomeInputUpdateDTO;
import pedro.cost.control.domain.income.dtos.IncomeOutputDTO;
import pedro.cost.control.domain.income.services.IncomeService;
import pedro.cost.control.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v2/incomes")
@RequiredArgsConstructor
public class IncomeController {
    private final IncomeService incomeService;

    @PostMapping
    public ResponseEntity<Void> createIncome(
            @Valid @RequestBody IncomeInputCreateDTO incomeInputCreateDTO,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        incomeService.createIncome(incomeInputCreateDTO, userDetails);

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping
    public ResponseEntity<LegacyPageResponse<IncomeOutputDTO>> getAllPageable(
            @RequestParam Integer page, @RequestParam Integer size, @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("referenceDate").descending());
        LegacyPageResponse<IncomeOutputDTO> allPageable = incomeService.getAllPageable(pageable, userDetails.getId());

        return ResponseEntity.ok(allPageable);
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncomeOutputDTO> getById(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(incomeService.getById(id, userDetails.getId()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<IncomeOutputDTO> update(
            @PathVariable Long id,
            @Valid @RequestBody IncomeInputUpdateDTO dto,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(incomeService.update(id, dto, userDetails.getId()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        incomeService.delete(id, userDetails.getId());

        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@RequestParam Long id, @AuthenticationPrincipal CustomUserDetails userDetails) {
        incomeService.delete(id, userDetails.getId());

        return ResponseEntity.noContent().build();
    }
}
