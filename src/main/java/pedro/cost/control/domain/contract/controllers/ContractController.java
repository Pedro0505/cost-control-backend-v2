package pedro.cost.control.domain.contract.controllers;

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
import pedro.cost.control.domain.contract.dtos.CltContractInputCreateDTO;
import pedro.cost.control.domain.contract.dtos.EmploymentContractOutputDTO;
import pedro.cost.control.domain.contract.dtos.PjContractInputCreateDTO;
import pedro.cost.control.domain.contract.enums.DeletedContractDataAction;
import pedro.cost.control.domain.contract.services.EmploymentContractService;
import pedro.cost.control.security.CustomUserDetails;

@RestController
@RequestMapping("/api/v2/contracts")
@RequiredArgsConstructor
public class ContractController {
    private final EmploymentContractService employmentContractService;

    @GetMapping
    public ResponseEntity<LegacyPageResponse<EmploymentContractOutputDTO>> getAllContractsPaged(
            @RequestParam Integer page, @RequestParam Integer size, @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("initDate", "endDate").descending());
        LegacyPageResponse<EmploymentContractOutputDTO> employmentContractPage = employmentContractService.getAllContractsPaged(
                pageable, userDetails.getId()
        );

        return ResponseEntity.ok(employmentContractPage);
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmploymentContractOutputDTO> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.ok(employmentContractService.getById(id, userDetails.getId()));
    }

    @PostMapping("/employment/pj")
    public ResponseEntity<Void> addNewPjContract(
            @Valid @RequestBody PjContractInputCreateDTO pjContractInputCreateDTO,
            @RequestParam(required = false) DeletedContractDataAction deletedDataAction,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        employmentContractService.addNewPjContract(pjContractInputCreateDTO, userDetails.getUser(), deletedDataAction);

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/employment/clt")
    public ResponseEntity<Void> addNewCltContract(
            @Valid @RequestBody CltContractInputCreateDTO cltContractInputCreateDTO,
            @RequestParam(required = false) DeletedContractDataAction deletedDataAction,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        employmentContractService.addNewCltContract(cltContractInputCreateDTO, userDetails.getUser(), deletedDataAction);

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PutMapping("/employment/pj/{id}")
    public ResponseEntity<EmploymentContractOutputDTO> updatePjContract(
            @PathVariable Long id,
            @Valid @RequestBody PjContractInputCreateDTO dto,
            @RequestParam(required = false) DeletedContractDataAction deletedDataAction,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(employmentContractService.updatePjContract(id, dto, userDetails.getId(), deletedDataAction));
    }

    @PutMapping("/employment/clt/{id}")
    public ResponseEntity<EmploymentContractOutputDTO> updateCltContract(
            @PathVariable Long id,
            @Valid @RequestBody CltContractInputCreateDTO dto,
            @RequestParam(required = false) DeletedContractDataAction deletedDataAction,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(employmentContractService.updateCltContract(id, dto, userDetails.getId(), deletedDataAction));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        employmentContractService.delete(id, userDetails.getId());

        return ResponseEntity.noContent().build();
    }
}
