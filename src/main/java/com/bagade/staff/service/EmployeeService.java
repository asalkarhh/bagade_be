package com.bagade.staff.service;

import com.bagade.auth.entity.UserAccount;
import com.bagade.auth.entity.UserRole;
import com.bagade.auth.repository.UserAccountRepository;
import com.bagade.catalog.util.CatalogValues;
import com.bagade.common.dto.PagedResponse;
import com.bagade.common.error.FieldErrorItem;
import com.bagade.common.error.RequestValidationException;
import com.bagade.common.error.ResourceNotFoundException;
import com.bagade.common.error.StaleVersionException;
import com.bagade.common.util.PaginationHelper;
import com.bagade.common.util.ReportingDateHelper;
import com.bagade.staff.dto.*;
import com.bagade.staff.entity.*;
import com.bagade.staff.repository.EmployeeLeaveRepository;
import com.bagade.staff.repository.EmployeePaymentRepository;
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
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class EmployeeService {

    private static final Pattern LEAVE_DAYS_PATTERN = Pattern.compile("^\\d{1,3}(\\.\\d)?$");
    private static final BigDecimal MAX_LEAVE_DAYS = new BigDecimal("365.0");

    private final EmployeeRepository employeeRepository;
    private final EmployeeLeaveRepository employeeLeaveRepository;
    private final EmployeePaymentRepository employeePaymentRepository;
    private final UserAccountRepository userAccountRepository;
    private final ZoneId shopZone;

    @PersistenceContext
    private EntityManager entityManager;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            EmployeeLeaveRepository employeeLeaveRepository,
            EmployeePaymentRepository employeePaymentRepository,
            UserAccountRepository userAccountRepository,
            @Value("${app.shop.timezone:Asia/Kolkata}") String shopTimezone) {
        this.employeeRepository = employeeRepository;
        this.employeeLeaveRepository = employeeLeaveRepository;
        this.employeePaymentRepository = employeePaymentRepository;
        this.userAccountRepository = userAccountRepository;
        this.shopZone = ZoneId.of(shopTimezone);
    }

    @Transactional(readOnly = true)
    public PagedResponse<EmployeeSummaryResponse> listEmployees(
            String search,
            Boolean active,
            int page,
            int size) {
        Pageable pageable = PaginationHelper.createPageable(page, size, Sort.unsorted());
        Page<Employee> employees = employeeRepository.searchEmployees(search, active, pageable);
        List<UUID> userIds = employees.getContent().stream()
                .map(Employee::getUserAccountId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<UUID, UserAccount> usersById = userIds.isEmpty()
                ? Map.of()
                : userAccountRepository.findAllById(userIds).stream()
                        .collect(Collectors.toMap(UserAccount::getId, Function.identity()));

        return PagedResponse.from(employees.map(emp -> toSummaryResponse(
                emp,
                emp.getUserAccountId() != null ? usersById.get(emp.getUserAccountId()) : null
        )));
    }

    @Transactional(readOnly = true)
    public EmployeeDetailResponse getEmployee(UUID employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return buildDetailResponse(employee);
    }

    @Transactional
    public EmployeeDetailResponse createEmployee(CreateEmployeeRequest request, UUID actorUserId) {
        String fullName = CatalogValues.normalizeOptionalText(request.fullName());
        String phone = CatalogValues.normalizeOptionalText(request.phone());
        String designation = CatalogValues.normalizeOptionalText(request.designation());
        validateRequiredEmployeeFields(fullName, phone, designation);
        validateEmployeeDates(request.joiningDate(), request.leavingDate());
        BigDecimal monthlySalary = CatalogValues.parsePrice(request.monthlySalary(), "monthlySalary");

        if (request.userAccountId() != null) {
            UserAccount user = userAccountRepository.findById(request.userAccountId())
                    .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
            if (user.getRole() != UserRole.WORKER) {
                throw new RequestValidationException("userAccountId", "Only staff (WORKER) accounts can be linked to an employee");
            }
            if (employeeRepository.findByUserAccountId(request.userAccountId()).isPresent()) {
                throw new RequestValidationException("userAccountId", "Selected login account is already linked to another employee");
            }
        }

        Instant now = Instant.now();
        Employee employee = employeeRepository.saveAndFlush(new Employee(
                fullName,
                phone,
                CatalogValues.normalizeOptionalText(request.alternatePhone()),
                CatalogValues.normalizeOptionalText(request.address()),
                designation,
                request.joiningDate(),
                request.leavingDate(),
                monthlySalary,
                CatalogValues.normalizeOptionalText(request.idProofType()),
                CatalogValues.normalizeOptionalText(request.idProofNumber()),
                CatalogValues.normalizeOptionalText(request.emergencyContactName()),
                CatalogValues.normalizeOptionalText(request.emergencyContactPhone()),
                CatalogValues.normalizeOptionalText(request.notes()),
                request.active() == null || request.active(),
                request.userAccountId(),
                now,
                actorUserId
        ));

        return buildDetailResponse(employee);
    }

    @Transactional
    public EmployeeDetailResponse updateEmployee(UUID employeeId, UpdateEmployeeRequest request) {
        Employee employee = employeeRepository.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        if (!Objects.equals(employee.getVersion(), request.expectedVersion())) {
            throw new StaleVersionException("Employee record was modified by another request");
        }

        if (request.fullName() != null) {
            String normalized = CatalogValues.normalizeOptionalText(request.fullName());
            if (normalized == null) {
                throw new RequestValidationException("fullName", "Full name must not be blank");
            }
            employee.setFullName(normalized);
        }
        if (request.phone() != null) {
            String normalized = CatalogValues.normalizeOptionalText(request.phone());
            if (normalized == null) {
                throw new RequestValidationException("phone", "Phone number must not be blank");
            }
            employee.setPhone(normalized);
        }
        if (request.alternatePhone() != null) {
            employee.setAlternatePhone(CatalogValues.normalizeOptionalText(request.alternatePhone()));
        }
        if (request.address() != null) {
            employee.setAddress(CatalogValues.normalizeOptionalText(request.address()));
        }
        if (request.designation() != null) {
            String normalized = CatalogValues.normalizeOptionalText(request.designation());
            if (normalized == null) {
                throw new RequestValidationException("designation", "Designation must not be blank");
            }
            employee.setDesignation(normalized);
        }
        if (request.joiningDate() != null) {
            employee.setJoiningDate(request.joiningDate());
        }
        if (Boolean.TRUE.equals(request.clearLeavingDate())) {
            employee.setLeavingDate(null);
        } else if (request.leavingDate() != null) {
            employee.setLeavingDate(request.leavingDate());
        }
        validateEmployeeDates(employee.getJoiningDate(), employee.getLeavingDate());

        if (request.monthlySalary() != null) {
            employee.setMonthlySalary(CatalogValues.parsePrice(request.monthlySalary(), "monthlySalary"));
        }
        if (request.idProofType() != null) {
            employee.setIdProofType(CatalogValues.normalizeOptionalText(request.idProofType()));
        }
        if (request.idProofNumber() != null) {
            employee.setIdProofNumber(CatalogValues.normalizeOptionalText(request.idProofNumber()));
        }
        if (request.emergencyContactName() != null) {
            employee.setEmergencyContactName(CatalogValues.normalizeOptionalText(request.emergencyContactName()));
        }
        if (request.emergencyContactPhone() != null) {
            employee.setEmergencyContactPhone(CatalogValues.normalizeOptionalText(request.emergencyContactPhone()));
        }
        if (request.notes() != null) {
            employee.setNotes(CatalogValues.normalizeOptionalText(request.notes()));
        }
        if (request.active() != null) {
            employee.setActive(request.active());
        }

        employee.touchUpdatedAt(Instant.now());
        entityManager.flush();
        return buildDetailResponse(employee);
    }

    @Transactional(readOnly = true)
    public PagedResponse<EmployeeLeaveResponse> listLeaves(
            UUID employeeId,
            LocalDate from,
            LocalDate to,
            LeaveType leaveType,
            LeaveStatus status,
            int page,
            int size) {
        ensureEmployeeExists(employeeId);
        ReportingDateHelper.validateDateRange(from, to);
        Pageable pageable = PaginationHelper.createPageable(page, size, Sort.unsorted());
        Page<EmployeeLeave> result = employeeLeaveRepository.searchLeaves(employeeId, from, to, leaveType, status, pageable);
        return PagedResponse.from(result.map(this::toLeaveResponse));
    }

    @Transactional
    public EmployeeLeaveResponse createLeave(
            UUID employeeId,
            CreateEmployeeLeaveRequest request,
            UUID actorUserId) {
        ensureEmployeeExists(employeeId);
        validateLeaveDates(request.startDate(), request.endDate());
        BigDecimal leaveDays = resolveLeaveDays(request.startDate(), request.endDate(), request.leaveType(), request.leaveDays());
        LeaveStatus status = request.status() != null ? request.status() : LeaveStatus.APPROVED;

        EmployeeLeave leave = employeeLeaveRepository.saveAndFlush(new EmployeeLeave(
                employeeId,
                request.startDate(),
                request.endDate(),
                leaveDays,
                request.leaveType(),
                status,
                CatalogValues.normalizeOptionalText(request.reason()),
                Instant.now(),
                actorUserId
        ));
        return toLeaveResponse(leave);
    }

    @Transactional
    public EmployeeLeaveResponse updateLeave(
            UUID employeeId,
            UUID leaveId,
            UpdateEmployeeLeaveRequest request) {
        ensureEmployeeExists(employeeId);
        EmployeeLeave leave = employeeLeaveRepository.findByIdAndEmployeeIdForUpdate(leaveId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave record not found"));

        if (!Objects.equals(leave.getVersion(), request.expectedVersion())) {
            throw new StaleVersionException("Leave record was modified by another request");
        }

        if (request.startDate() != null) {
            leave.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            leave.setEndDate(request.endDate());
        }
        validateLeaveDates(leave.getStartDate(), leave.getEndDate());

        if (request.leaveType() != null) {
            leave.setLeaveType(request.leaveType());
        }
        if (request.leaveDays() != null) {
            leave.setLeaveDays(parsePositiveLeaveDays(request.leaveDays()));
        }
        if (request.status() != null) {
            leave.setStatus(request.status());
        }
        if (request.reason() != null) {
            leave.setReason(CatalogValues.normalizeOptionalText(request.reason()));
        }

        leave.touchUpdatedAt(Instant.now());
        entityManager.flush();
        return toLeaveResponse(leave);
    }

    @Transactional
    public void deleteLeave(UUID employeeId, UUID leaveId) {
        ensureEmployeeExists(employeeId);
        EmployeeLeave leave = employeeLeaveRepository.findByIdAndEmployeeIdForUpdate(leaveId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave record not found"));
        employeeLeaveRepository.delete(leave);
    }

    @Transactional(readOnly = true)
    public PagedResponse<EmployeePaymentResponse> listPayments(
            UUID employeeId,
            LocalDate from,
            LocalDate to,
            EmployeePaymentType paymentType,
            int page,
            int size) {
        ensureEmployeeExists(employeeId);
        ReportingDateHelper.validateDateRange(from, to);
        Pageable pageable = PaginationHelper.createPageable(page, size, Sort.unsorted());
        Page<EmployeePayment> result = employeePaymentRepository.searchPayments(employeeId, from, to, paymentType, pageable);
        return PagedResponse.from(result.map(this::toPaymentResponse));
    }

    @Transactional
    public EmployeePaymentResponse createPayment(
            UUID employeeId,
            CreateEmployeePaymentRequest request,
            UUID actorUserId) {
        ensureEmployeeExists(employeeId);
        BigDecimal amount = parsePositiveAmount(request.amount());

        EmployeePayment payment = employeePaymentRepository.saveAndFlush(new EmployeePayment(
                employeeId,
                request.paymentDate(),
                amount,
                request.paymentType(),
                request.paymentMode(),
                CatalogValues.normalizeOptionalText(request.salaryPeriod()),
                CatalogValues.normalizeOptionalText(request.referenceNumber()),
                CatalogValues.normalizeOptionalText(request.notes()),
                Instant.now(),
                actorUserId
        ));
        return toPaymentResponse(payment);
    }

    @Transactional
    public EmployeePaymentResponse updatePayment(
            UUID employeeId,
            UUID paymentId,
            UpdateEmployeePaymentRequest request) {
        ensureEmployeeExists(employeeId);
        EmployeePayment payment = employeePaymentRepository.findByIdAndEmployeeIdForUpdate(paymentId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment record not found"));

        if (!Objects.equals(payment.getVersion(), request.expectedVersion())) {
            throw new StaleVersionException("Payment record was modified by another request");
        }

        if (request.paymentDate() != null) {
            payment.setPaymentDate(request.paymentDate());
        }
        if (request.amount() != null) {
            payment.setAmount(parsePositiveAmount(request.amount()));
        }
        if (request.paymentType() != null) {
            payment.setPaymentType(request.paymentType());
        }
        if (request.paymentMode() != null) {
            payment.setPaymentMode(request.paymentMode());
        }
        if (request.salaryPeriod() != null) {
            payment.setSalaryPeriod(CatalogValues.normalizeOptionalText(request.salaryPeriod()));
        }
        if (request.referenceNumber() != null) {
            payment.setReferenceNumber(CatalogValues.normalizeOptionalText(request.referenceNumber()));
        }
        if (request.notes() != null) {
            payment.setNotes(CatalogValues.normalizeOptionalText(request.notes()));
        }

        payment.touchUpdatedAt(Instant.now());
        entityManager.flush();
        return toPaymentResponse(payment);
    }

    @Transactional
    public void deletePayment(UUID employeeId, UUID paymentId) {
        ensureEmployeeExists(employeeId);
        EmployeePayment payment = employeePaymentRepository.findByIdAndEmployeeIdForUpdate(paymentId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment record not found"));
        employeePaymentRepository.delete(payment);
    }

    private void ensureEmployeeExists(UUID employeeId) {
        if (!employeeRepository.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found");
        }
    }

    private void validateRequiredEmployeeFields(String fullName, String phone, String designation) {
        List<FieldErrorItem> errors = new ArrayList<>();
        if (fullName == null) {
            errors.add(new FieldErrorItem("fullName", "Full name is required"));
        }
        if (phone == null) {
            errors.add(new FieldErrorItem("phone", "Phone number is required"));
        }
        if (designation == null) {
            errors.add(new FieldErrorItem("designation", "Designation is required"));
        }
        if (!errors.isEmpty()) {
            throw new RequestValidationException("Validation failed", errors);
        }
    }

    private void validateEmployeeDates(LocalDate joiningDate, LocalDate leavingDate) {
        if (joiningDate != null && leavingDate != null && leavingDate.isBefore(joiningDate)) {
            throw new RequestValidationException(
                    "Validation failed",
                    List.of(new FieldErrorItem("leavingDate", "Leaving date must not be before joining date"))
            );
        }
    }

    private void validateLeaveDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new RequestValidationException(
                    "Validation failed",
                    List.of(
                            new FieldErrorItem("startDate", "Start date must not be after end date"),
                            new FieldErrorItem("endDate", "End date must not be before start date")
                    )
            );
        }
    }

    private BigDecimal resolveLeaveDays(LocalDate startDate, LocalDate endDate, LeaveType leaveType, String rawLeaveDays) {
        if (rawLeaveDays == null || rawLeaveDays.trim().isEmpty()) {
            if (leaveType == LeaveType.HALF_DAY && startDate.equals(endDate)) {
                return new BigDecimal("0.5");
            }
            long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
            return BigDecimal.valueOf(days).setScale(1, RoundingMode.UNNECESSARY);
        }
        return parsePositiveLeaveDays(rawLeaveDays);
    }

    private BigDecimal parsePositiveLeaveDays(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (!LEAVE_DAYS_PATTERN.matcher(trimmed).matches()) {
            throw new RequestValidationException("leaveDays", "Leave days must be a positive number with at most 1 decimal place (e.g. 0.5, 1, 2.5)");
        }
        BigDecimal parsed = new BigDecimal(trimmed).setScale(1, RoundingMode.UNNECESSARY);
        if (parsed.compareTo(BigDecimal.ZERO) <= 0 || parsed.compareTo(MAX_LEAVE_DAYS) > 0) {
            throw new RequestValidationException("leaveDays", "Leave days must be greater than 0 and at most 365");
        }
        return parsed;
    }

    private BigDecimal parsePositiveAmount(String raw) {
        BigDecimal amount = CatalogValues.parsePrice(raw, "amount");
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RequestValidationException("amount", "Payment amount must be greater than 0.00");
        }
        return amount;
    }

    private EmployeeDetailResponse buildDetailResponse(Employee employee) {
        UserAccount linkedUser = employee.getUserAccountId() != null
                ? userAccountRepository.findById(employee.getUserAccountId()).orElse(null)
                : null;

        YearMonth currentMonth = YearMonth.now(shopZone);
        LocalDate monthStart = currentMonth.atDay(1);
        LocalDate monthEnd = currentMonth.atEndOfMonth();

        BigDecimal totalApprovedLeaves = employeeLeaveRepository.sumApprovedLeaveDays(employee.getId());
        BigDecimal monthApprovedLeaves = employeeLeaveRepository.sumApprovedLeaveDaysInRange(employee.getId(), monthStart, monthEnd);
        BigDecimal totalPaid = employeePaymentRepository.sumTotalPaid(employee.getId());
        BigDecimal monthPaid = employeePaymentRepository.sumPaidInRange(employee.getId(), monthStart, monthEnd);
        Optional<EmployeePayment> lastPayment = employeePaymentRepository.findTopByEmployeeIdOrderByPaymentDateDescCreatedAtDescIdDesc(employee.getId());

        return new EmployeeDetailResponse(
                employee.getId(),
                employee.getFullName(),
                employee.getPhone(),
                employee.getAlternatePhone(),
                employee.getAddress(),
                employee.getDesignation(),
                employee.getJoiningDate(),
                employee.getLeavingDate(),
                CatalogValues.formatPrice(employee.getMonthlySalary()),
                employee.getIdProofType(),
                employee.getIdProofNumber(),
                employee.getEmergencyContactName(),
                employee.getEmergencyContactPhone(),
                employee.getNotes(),
                employee.isActive(),
                toLinkedUserSummary(linkedUser),
                formatLeaveDays(totalApprovedLeaves),
                formatLeaveDays(monthApprovedLeaves),
                CatalogValues.formatPrice(totalPaid),
                CatalogValues.formatPrice(monthPaid),
                lastPayment.map(EmployeePayment::getPaymentDate).orElse(null),
                lastPayment.map(p -> CatalogValues.formatPrice(p.getAmount())).orElse(null),
                employee.getCreatedAt(),
                employee.getUpdatedAt(),
                employee.getVersion()
        );
    }

    private EmployeeSummaryResponse toSummaryResponse(Employee employee, UserAccount linkedUser) {
        return new EmployeeSummaryResponse(
                employee.getId(),
                employee.getFullName(),
                employee.getPhone(),
                employee.getDesignation(),
                employee.getJoiningDate(),
                employee.getLeavingDate(),
                CatalogValues.formatPrice(employee.getMonthlySalary()),
                employee.isActive(),
                toLinkedUserSummary(linkedUser),
                employee.getVersion()
        );
    }

    private LinkedUserSummary toLinkedUserSummary(UserAccount user) {
        if (user == null) {
            return null;
        }
        return new LinkedUserSummary(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole(),
                user.isActive()
        );
    }

    private EmployeeLeaveResponse toLeaveResponse(EmployeeLeave leave) {
        return new EmployeeLeaveResponse(
                leave.getId(),
                leave.getEmployeeId(),
                leave.getStartDate(),
                leave.getEndDate(),
                formatLeaveDays(leave.getLeaveDays()),
                leave.getLeaveType(),
                leave.getStatus(),
                leave.getReason(),
                leave.getCreatedAt(),
                leave.getUpdatedAt(),
                leave.getVersion()
        );
    }

    private EmployeePaymentResponse toPaymentResponse(EmployeePayment payment) {
        return new EmployeePaymentResponse(
                payment.getId(),
                payment.getEmployeeId(),
                payment.getPaymentDate(),
                CatalogValues.formatPrice(payment.getAmount()),
                payment.getPaymentType(),
                payment.getPaymentMode(),
                payment.getSalaryPeriod(),
                payment.getReferenceNumber(),
                payment.getNotes(),
                payment.getCreatedAt(),
                payment.getUpdatedAt(),
                payment.getVersion()
        );
    }

    private String formatLeaveDays(BigDecimal value) {
        if (value == null) {
            return "0.0";
        }
        return value.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }
}
