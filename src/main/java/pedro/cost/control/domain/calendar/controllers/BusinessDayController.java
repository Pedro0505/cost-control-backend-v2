package pedro.cost.control.domain.calendar.controllers;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.calendar.dtos.BusinessDaysOutputDTO;
import pedro.cost.control.domain.calendar.services.BusinessDayService;

import java.time.LocalDate;
import java.time.YearMonth;

@RestController
@RequestMapping("/api/v2/business-days")
@RequiredArgsConstructor
public class BusinessDayController {

    private final BusinessDayService businessDayService;

    /** Sugestão para uma renda PJ: dias úteis do mês anterior à data da renda (hoje, se omitida). */
    @GetMapping("/pj-income-suggestion")
    public ResponseEntity<BusinessDaysOutputDTO> getPjIncomeSuggestion(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referenceDate
    ) {
        LocalDate date = referenceDate != null ? referenceDate : LocalDate.now();
        return ResponseEntity.ok(businessDayService.getBusinessDaysWorkedBefore(date));
    }

    @GetMapping("/{year}/{month}")
    public ResponseEntity<BusinessDaysOutputDTO> getByMonth(@PathVariable int year, @PathVariable int month) {
        if (month < 1 || month > 12 || year < 1900 || year > 2999) {
            throw new BadRequestException("Mês ou ano inválido");
        }
        return ResponseEntity.ok(businessDayService.getBusinessDays(YearMonth.of(year, month)));
    }
}
