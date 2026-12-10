package pedro.cost.control.domain.creditcard.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import pedro.cost.control.config.exceptions.BadRequestException;
import pedro.cost.control.domain.creditcard.contexts.CostFileDiscriminationContext;
import pedro.cost.control.domain.creditcard.emuns.ContentType;
import pedro.cost.control.domain.creditcard.entities.CreditCardExpense;
import pedro.cost.control.domain.creditcard.implementations.ReadFilesImplementations;
import pedro.cost.control.domain.creditcard.mapper.CreditCardExpenseMapper;
import pedro.cost.control.domain.user.repositories.UserRepository;
import pedro.cost.control.security.CustomUserDetails;
import pedro.cost.control.utils.MonthYearUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FileService {

    private final Map<String, ReadFilesImplementations> readers;
    private final CreditCardExpensesHandler creditCardExpensesHandler;
    private final CreditCardExpenseMapper creditCardExpenseMapper;
    private final CreditCardExpenseService creditCardExpenseService;
    private final UserRepository userRepository;

    @Transactional
    public void uploadInvoiceFile(MultipartFile file, Integer invoiceReferenceYear, Integer invoiceReferenceMonth, CustomUserDetails userDetails) {
        MonthYearUtils.validateMonthAndYear(invoiceReferenceYear, invoiceReferenceMonth);

        ReadFilesImplementations reader = resolveReader(file);

        userRepository.findByIdForUpdate(userDetails.getId());

        List<CostFileDiscriminationContext> fileContent = reader.read(file);

        List<CostFileDiscriminationContext> normalized = creditCardExpensesHandler.getNormalizedExpensesDescriptions(
                fileContent, invoiceReferenceYear, invoiceReferenceMonth, userDetails.getId()
        );

        List<CreditCardExpense> expenses = creditCardExpenseMapper.toEntityList(normalized);

        expenses.forEach(expense -> expense.setUser(userDetails.getUser()));

        creditCardExpenseService.deleteAllByYearAndMonth(invoiceReferenceYear, invoiceReferenceMonth, userDetails.getId());

        creditCardExpenseService.saveAll(expenses);
    }

    private ReadFilesImplementations resolveReader(MultipartFile file) {
        ReadFilesImplementations reader = file.getContentType() == null ? null : readers.get(file.getContentType());

        String filename = file.getOriginalFilename();
        if (reader == null && filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            reader = readers.get(ContentType.CSV.get());
        }

        if (reader == null) {
            throw new BadRequestException("Formato de arquivo não suportado. Envie um arquivo CSV");
        }

        return reader;
    }
}
