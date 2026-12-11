package com.bagade.staff.service;

import com.bagade.auth.entity.UserAccount;
import com.bagade.auth.entity.UserRole;
import com.bagade.auth.repository.UserAccountRepository;
import com.bagade.catalog.util.CatalogValues;
import com.bagade.common.error.DuplicateUsernameException;
import com.bagade.common.error.RequestValidationException;
import com.bagade.common.error.ResourceNotFoundException;
import com.bagade.staff.dto.CreateStaffUserRequest;
import com.bagade.staff.dto.ResetStaffPasswordRequest;
import com.bagade.staff.dto.StaffUserResponse;
import com.bagade.staff.dto.UpdateStaffUserRequest;
import com.bagade.staff.entity.Employee;
import com.bagade.staff.repository.EmployeeRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class StaffUserService {

    private final UserAccountRepository userAccountRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;

    @PersistenceContext
    private EntityManager entityManager;

    public StaffUserService(
            UserAccountRepository userAccountRepository,
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder) {
        this.userAccountRepository = userAccountRepository;
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<StaffUserResponse> listUsers() {
        List<UserAccount> users = userAccountRepository.findAllByOrderByRoleAscDisplayNameAscUsernameAsc();
        if (users.isEmpty()) {
            return List.of();
        }
        List<UUID> userIds = users.stream().map(UserAccount::getId).toList();
        Map<UUID, Employee> employeeByUserId = employeeRepository.findByUserAccountIdIn(userIds).stream()
                .collect(Collectors.toMap(Employee::getUserAccountId, Function.identity(), (a, b) -> a));

        return users.stream()
                .map(user -> toResponse(user, employeeByUserId.get(user.getId())))
                .toList();
    }

    @Transactional
    public StaffUserResponse createStaffUser(CreateStaffUserRequest request) {
        String username = CatalogValues.normalizeRequiredText(request.username());
        if (username == null || username.length() < 3 || username.length() > 100) {
            throw new RequestValidationException("username", "Username must be between 3 and 100 characters");
        }
        if (username.chars().anyMatch(Character::isWhitespace)) {
            throw new RequestValidationException("username", "Username must not contain spaces");
        }
        if (userAccountRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateUsernameException("A user account with this username already exists");
        }

        String displayName = CatalogValues.normalizeOptionalText(request.displayName());
        if (displayName == null) {
            throw new RequestValidationException("displayName", "Display name is required");
        }

        String password = request.password();
        if (password == null || password.isBlank() || password.length() < 6 || password.length() > 100) {
            throw new RequestValidationException("password", "Password must be between 6 and 100 characters");
        }

        Employee employeeToLink = null;
        if (request.employeeId() != null) {
            employeeToLink = employeeRepository.findByIdForUpdate(request.employeeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
            if (employeeToLink.getUserAccountId() != null) {
                throw new RequestValidationException("employeeId", "Selected employee already has a linked login account");
            }
        }

        boolean active = request.active() == null || request.active();
        UserAccount user = userAccountRepository.saveAndFlush(new UserAccount(
                username,
                displayName,
                passwordEncoder.encode(password),
                UserRole.WORKER,
                active
        ));

        if (employeeToLink != null) {
            employeeToLink.setUserAccountId(user.getId());
            employeeToLink.touchUpdatedAt(Instant.now());
            entityManager.flush();
        }

        return toResponse(user, employeeToLink);
    }

    @Transactional
    public StaffUserResponse updateStaffUser(UUID userId, UpdateStaffUserRequest request) {
        if (request.displayName() == null
                && request.active() == null
                && request.employeeId() == null
                && !Boolean.TRUE.equals(request.clearEmployeeLink())) {
            throw new RequestValidationException("user", "At least one field must be provided");
        }

        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (user.getRole() != UserRole.WORKER) {
            throw new RequestValidationException("userId", "Only staff (WORKER) accounts can be modified here");
        }

        if (request.displayName() != null) {
            String normalizedDisplayName = CatalogValues.normalizeOptionalText(request.displayName());
            if (normalizedDisplayName == null) {
                throw new RequestValidationException("displayName", "Display name must not be blank");
            }
            user.setDisplayName(normalizedDisplayName);
        }

        if (request.active() != null) {
            user.setActive(request.active());
        }

        Employee currentEmployee = employeeRepository.findByUserAccountId(user.getId()).orElse(null);

        if (Boolean.TRUE.equals(request.clearEmployeeLink())) {
            if (currentEmployee != null) {
                currentEmployee.setUserAccountId(null);
                currentEmployee.touchUpdatedAt(Instant.now());
                currentEmployee = null;
            }
        } else if (request.employeeId() != null) {
            if (currentEmployee == null || !currentEmployee.getId().equals(request.employeeId())) {
                Employee targetEmployee = employeeRepository.findByIdForUpdate(request.employeeId())
                        .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
                if (targetEmployee.getUserAccountId() != null
                        && !targetEmployee.getUserAccountId().equals(user.getId())) {
                    throw new RequestValidationException("employeeId", "Selected employee already has a linked login account");
                }
                if (currentEmployee != null) {
                    currentEmployee.setUserAccountId(null);
                    currentEmployee.touchUpdatedAt(Instant.now());
                    entityManager.flush();
                }
                targetEmployee.setUserAccountId(user.getId());
                targetEmployee.touchUpdatedAt(Instant.now());
                currentEmployee = targetEmployee;
            }
        }

        entityManager.flush();
        return toResponse(user, currentEmployee);
    }

    @Transactional
    public StaffUserResponse resetPassword(UUID userId, ResetStaffPasswordRequest request) {
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        if (user.getRole() != UserRole.WORKER) {
            throw new RequestValidationException("userId", "Only staff (WORKER) account passwords can be reset here");
        }

        String password = request.newPassword();
        if (password == null || password.isBlank() || password.length() < 6 || password.length() > 100) {
            throw new RequestValidationException("newPassword", "Password must be between 6 and 100 characters");
        }

        user.setPasswordHash(passwordEncoder.encode(password));
        entityManager.flush();

        Employee linkedEmployee = employeeRepository.findByUserAccountId(user.getId()).orElse(null);
        return toResponse(user, linkedEmployee);
    }

    private StaffUserResponse toResponse(UserAccount user, Employee linkedEmployee) {
        return new StaffUserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt(),
                linkedEmployee != null ? linkedEmployee.getId() : null,
                linkedEmployee != null ? linkedEmployee.getFullName() : null
        );
    }
}
