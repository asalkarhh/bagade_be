package com.bagade.expense.service;

import com.bagade.auth.entity.UserAccount;
import com.bagade.auth.repository.UserAccountRepository;
import com.bagade.billing.entity.Customer;
import com.bagade.billing.repository.CustomerRepository;
import com.bagade.catalog.util.CatalogValues;
import com.bagade.common.dto.PagedResponse;
import com.bagade.common.error.FieldErrorItem;
import com.bagade.common.error.RequestValidationException;
import com.bagade.common.error.ResourceNotFoundException;
import com.bagade.common.error.StaleVersionException;
import com.bagade.common.util.PaginationHelper;
import com.bagade.expense.dto.CreateExpenseRequest;
import com.bagade.expense.dto.ExpenseDailySummaryResponse;
import com.bagade.expense.dto.ExpenseResponse;
import com.bagade.expense.dto.UpdateExpenseRequest;
import com.bagade.expense.entity.Expense;
import com.bagade.expense.entity.ExpenseRelatedToType;
import com.bagade.expense.repository.ExpenseRepository;
import com.bagade.staff.entity.Employee;
import com.bagade.staff.repository.EmployeeRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final EmployeeRepository employeeRepository;
    private final CustomerRepository customerRepository;
    private final UserAccountRepository userAccountRepository;
    private final ZoneId shopZone;

    @PersistenceContext
    private EntityManager entityManager;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            EmployeeRepository employeeRepository,
            CustomerRepository customerRepository,
            UserAccountRepository userAccountRepository,
            @Value("${app.shop.timezone:Asia/Kolkata}") String shopTimezone) {
        this.expenseRepository = expenseRepository;
        this.employeeRepository = employeeRepository;
        this.customerRepository = customerRepository;
        this.userAccountRepository = userAccountRepository;
        this.shopZone = ZoneId.of(shopTimezone);
    }

    @Transactional(readOnly = true)
    public PagedResponse<ExpenseResponse> listExpenses(
            LocalDate from,
            LocalDate to,
            String category,
            ExpenseRelatedToType relatedToType,
            UUID createdBy,
            boolean includeCreatorDetails,
            int page,
            int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new RequestValidationException(
                    "Validation failed",
                    List.of(
                            new FieldErrorItem("from", "'from' date must not be after 'to' date"),
                            new FieldErrorItem("to", "'to' date must not be before 'from' date")
                    )
            );
        }

        Pageable pageable = PaginationHelper.createPageable(page, size, Sort.unsorted());
        String normalizedCategory = CatalogValues.normalizeOptionalText(category);
        UUID effectiveCreatedBy = includeCreatorDetails ? createdBy : null;
        Page<Expense> result = expenseRepository.searchExpenses(
                from, to, normalizedCategory, relatedToType, effectiveCreatedBy, pageable
        );

        Map<UUID, UserAccount> creatorsById = Map.of();
        if (includeCreatorDetails && !result.isEmpty()) {
            List<UUID> creatorIds = result.getContent().stream()
                    .map(Expense::getCreatedBy)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            if (!creatorIds.isEmpty()) {
                creatorsById = userAccountRepository.findAllById(creatorIds).stream()
                        .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
            }
        }

        final Map<UUID, UserAccount> creatorLookup = creatorsById;
        return PagedResponse.from(result.map(expense -> toResponse(
                expense,
                includeCreatorDetails ? creatorLookup.get(expense.getCreatedBy()) : null
        )));
    }

    @Transactional(readOnly = true)
    public ExpenseDailySummaryResponse getDailySummary(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now(shopZone);
        BigDecimal total = expenseRepository.sumAmountByDate(targetDate);
        BigDecimal shop = expenseRepository.sumAmountByDateAndRelatedToType(targetDate, ExpenseRelatedToType.SHOP);
        BigDecimal staff = expenseRepository.sumAmountByDateAndRelatedToType(targetDate, ExpenseRelatedToType.STAFF);
        BigDecimal customer = expenseRepository.sumAmountByDateAndRelatedToType(targetDate, ExpenseRelatedToType.CUSTOMER);
        long count = expenseRepository.countByExpenseDate(targetDate);

        return new ExpenseDailySummaryResponse(
                targetDate,
                CatalogValues.formatPrice(total),
                CatalogValues.formatPrice(shop),
                CatalogValues.formatPrice(staff),
                CatalogValues.formatPrice(customer),
                count
        );
    }

    @Transactional
    public ExpenseResponse createExpense(
            CreateExpenseRequest request,
            UUID actorUserId,
            boolean includeCreatorDetails) {
        String category = CatalogValues.normalizeRequiredText(request.category());
        BigDecimal amount = parsePositiveAmount(request.amount());
        String notes = CatalogValues.normalizeOptionalText(request.notes());

        ExpenseRelatedToType relatedToType = request.relatedToType() != null
                ? request.relatedToType()
                : ExpenseRelatedToType.SHOP;
        ResolvedRelation relation = resolveRelation(
                relatedToType,
                request.relatedPartyName(),
                request.employeeId(),
                request.customerId()
        );

        Expense expense = expenseRepository.saveAndFlush(new Expense(
                request.expenseDate(),
                category,
                amount,
                request.paymentMode(),
                notes,
                relatedToType,
                relation.relatedPartyName(),
                relation.employeeId(),
                relation.customerId(),
                Instant.now(),
                actorUserId
        ));
        UserAccount creator = includeCreatorDetails
                ? userAccountRepository.findById(expense.getCreatedBy()).orElse(null)
                : null;
        return toResponse(expense, creator);
    }

    @Transactional
    public ExpenseResponse updateExpense(
            UUID expenseId,
            UpdateExpenseRequest request,
            boolean includeCreatorDetails) {
        if (request.expenseDate() == null
                && request.category() == null
                && request.amount() == null
                && request.paymentMode() == null
                && request.notes() == null
                && request.relatedToType() == null
                && request.relatedPartyName() == null
                && request.employeeId() == null
                && request.customerId() == null) {
            throw new RequestValidationException("expense", "At least one editable field must be provided");
        }

        String normalizedCategory = null;
        if (request.category() != null) {
            normalizedCategory = CatalogValues.normalizeOptionalText(request.category());
            if (normalizedCategory == null) {
                throw new RequestValidationException("category", "Expense category must not be blank");
            }
        }

        BigDecimal parsedAmount = null;
        if (request.amount() != null) {
            parsedAmount = parsePositiveAmount(request.amount());
        }

        Expense expense = expenseRepository.findByIdForUpdate(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));

        if (!Objects.equals(expense.getVersion(), request.expectedVersion())) {
            throw new StaleVersionException("Expense was modified by another request");
        }

        if (request.expenseDate() != null) {
            expense.setExpenseDate(request.expenseDate());
        }
        if (normalizedCategory != null) {
            expense.setCategory(normalizedCategory);
        }
        if (parsedAmount != null) {
            expense.setAmount(parsedAmount);
        }
        if (request.paymentMode() != null) {
            expense.setPaymentMode(request.paymentMode());
        }
        if (request.notes() != null) {
            expense.setNotes(CatalogValues.normalizeOptionalText(request.notes()));
        }

        if (request.relatedToType() != null
                || request.relatedPartyName() != null
                || request.employeeId() != null
                || request.customerId() != null) {
            ExpenseRelatedToType nextType = request.relatedToType() != null
                    ? request.relatedToType()
                    : expense.getRelatedToType();
            String nextName = request.relatedPartyName() != null
                    ? request.relatedPartyName()
                    : (nextType == expense.getRelatedToType() ? expense.getRelatedPartyName() : null);
            UUID nextEmployeeId = request.employeeId() != null
                    ? request.employeeId()
                    : (nextType == ExpenseRelatedToType.STAFF && request.relatedPartyName() == null ? expense.getEmployeeId() : null);
            UUID nextCustomerId = request.customerId() != null
                    ? request.customerId()
                    : (nextType == ExpenseRelatedToType.CUSTOMER && request.relatedPartyName() == null ? expense.getCustomerId() : null);

            ResolvedRelation relation = resolveRelation(nextType, nextName, nextEmployeeId, nextCustomerId);
            expense.setRelatedToType(nextType);
            expense.setRelatedPartyName(relation.relatedPartyName());
            expense.setEmployeeId(relation.employeeId());
            expense.setCustomerId(relation.customerId());
        }

        expense.touchUpdatedAt(Instant.now());
        entityManager.flush();

        UserAccount creator = includeCreatorDetails
                ? userAccountRepository.findById(expense.getCreatedBy()).orElse(null)
                : null;
        return toResponse(expense, creator);
    }

    private record ResolvedRelation(String relatedPartyName, UUID employeeId, UUID customerId) {}

    private ResolvedRelation resolveRelation(
            ExpenseRelatedToType relatedToType,
            String rawPartyName,
            UUID employeeId,
            UUID customerId) {
        String partyName = CatalogValues.normalizeOptionalText(rawPartyName);

        if (relatedToType == ExpenseRelatedToType.STAFF) {
            if (employeeId != null) {
                Employee employee = employeeRepository.findById(employeeId)
                        .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
                return new ResolvedRelation(
                        partyName != null ? partyName : employee.getFullName(),
                        employee.getId(),
                        null
                );
            }
            return new ResolvedRelation(partyName, null, null);
        }

        if (relatedToType == ExpenseRelatedToType.CUSTOMER) {
            if (customerId != null) {
                Customer customer = customerRepository.findById(customerId)
                        .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
                return new ResolvedRelation(
                        partyName != null ? partyName : customer.getName(),
                        null,
                        customer.getId()
                );
            }
            return new ResolvedRelation(partyName, null, null);
        }

        return new ResolvedRelation(partyName, null, null);
    }

    private BigDecimal parsePositiveAmount(String raw) {
        BigDecimal amount = CatalogValues.parsePrice(raw, "amount");
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RequestValidationException("amount", "Expense amount must be greater than 0.00");
        }
        return amount;
    }

    private ExpenseResponse toResponse(Expense expense, UserAccount creator) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getExpenseDate(),
                expense.getCategory(),
                CatalogValues.formatPrice(expense.getAmount()),
                expense.getPaymentMode(),
                expense.getNotes(),
                expense.getRelatedToType(),
                expense.getRelatedPartyName(),
                expense.getEmployeeId(),
                expense.getCustomerId(),
                creator != null ? creator.getDisplayName() : null,
                creator != null ? creator.getUsername() : null,
                creator != null ? creator.getRole() : null,
                expense.getVersion()
        );
    }
}
