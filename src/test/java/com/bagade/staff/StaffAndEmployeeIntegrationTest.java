package com.bagade.staff;

import com.bagade.auth.entity.UserAccount;
import com.bagade.auth.entity.UserRole;
import com.bagade.auth.repository.UserAccountRepository;
import com.bagade.staff.repository.EmployeeLeaveRepository;
import com.bagade.staff.repository.EmployeePaymentRepository;
import com.bagade.staff.repository.EmployeeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaffAndEmployeeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private EmployeeLeaveRepository employeeLeaveRepository;

    @Autowired
    private EmployeePaymentRepository employeePaymentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private UserAccount ownerUser;
    private UserAccount workerUser;

    @BeforeEach
    void setUp() {
        cleanUp();

        ownerUser = userAccountRepository.save(new UserAccount(
                "staff_test_owner",
                "Shop Owner",
                passwordEncoder.encode("OwnerPass123!"),
                UserRole.OWNER,
                true
        ));

        workerUser = userAccountRepository.save(new UserAccount(
                "staff_test_worker",
                "Existing Counter",
                passwordEncoder.encode("WorkerPass123!"),
                UserRole.WORKER,
                true
        ));
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    private void cleanUp() {
        employeePaymentRepository.deleteAll();
        employeeLeaveRepository.deleteAll();
        employeeRepository.deleteAll();
        userAccountRepository.findByUsernameIgnoreCase("counter_away").ifPresent(userAccountRepository::delete);
        userAccountRepository.findByUsernameIgnoreCase("staff_test_worker").ifPresent(userAccountRepository::delete);
        userAccountRepository.findByUsernameIgnoreCase("staff_test_owner").ifPresent(userAccountRepository::delete);
    }

    private record CsrfContext(String token, MockHttpSession session) {}

    private CsrfContext fetchCsrf(MockHttpSession existingSession) throws Exception {
        var req = get("/api/v1/auth/csrf");
        if (existingSession != null) {
            req.session(existingSession);
        }
        MvcResult result = mockMvc.perform(req)
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new CsrfContext(json.get("csrfToken").asText(), (MockHttpSession) result.getRequest().getSession(false));
    }

    private MockHttpSession signIn(String username, String password) throws Exception {
        CsrfContext csrf = fetchCsrf(null);
        String body = objectMapper.writeValueAsString(Map.of(
                "username", username,
                "password", password
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/session")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    @DisplayName("Only OWNER can access /api/v1/staff/** endpoints; WORKER receives 403 ACCESS_DENIED")
    void ownerOnlyEnforcement() throws Exception {
        mockMvc.perform(get("/api/v1/staff/employees"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/staff/users"))
                .andExpect(status().isUnauthorized());

        MockHttpSession workerSession = signIn("staff_test_worker", "WorkerPass123!");
        CsrfContext workerCsrf = fetchCsrf(workerSession);

        mockMvc.perform(get("/api/v1/staff/employees").session(workerSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/staff/users").session(workerSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(post("/api/v1/staff/users")
                        .session(workerCsrf.session())
                        .header("X-CSRF-Token", workerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "sneaky",
                                "displayName", "Sneaky",
                                "password", "Pass12345"
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    @DisplayName("Owner can create billing/stock WORKER user, new user can access billing and inventory but not owner modules, and owner can disable/reset password")
    void ownerManagesBillingAndStockUser() throws Exception {
        MockHttpSession ownerSession = signIn("staff_test_owner", "OwnerPass123!");
        CsrfContext csrf = fetchCsrf(ownerSession);

        // Create employee first
        Map<String, Object> empReq = new LinkedHashMap<>();
        empReq.put("fullName", "Ramesh Kulkarni");
        empReq.put("phone", "9876543210");
        empReq.put("designation", "Counter Manager");
        empReq.put("joiningDate", LocalDate.now().minusMonths(6).toString());
        empReq.put("monthlySalary", "18000.00");

        MvcResult empResult = mockMvc.perform(post("/api/v1/staff/employees")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(empReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Ramesh Kulkarni"))
                .andReturn();
        String employeeId = objectMapper.readTree(empResult.getResponse().getContentAsString()).get("employeeId").asText();

        // Owner creates a billing & stock user linked to Ramesh
        csrf = fetchCsrf(ownerSession);
        MvcResult userResult = mockMvc.perform(post("/api/v1/staff/users")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "counter_away",
                                "displayName", "Ramesh Counter",
                                "password", "ShopAway123!",
                                "employeeId", employeeId
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("counter_away"))
                .andExpect(jsonPath("$.role").value("WORKER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.employeeId").value(employeeId))
                .andReturn();

        String createdUserId = objectMapper.readTree(userResult.getResponse().getContentAsString()).get("userId").asText();

        // Duplicate username returns 409 DUPLICATE_USERNAME
        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(post("/api/v1/staff/users")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "COUNTER_AWAY",
                                "displayName", "Dup",
                                "password", "ShopAway123!"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_USERNAME"));

        // New user signs in -> can access billing & inventory, blocked from reports & staff
        MockHttpSession newWorkerSession = signIn("counter_away", "ShopAway123!");
        mockMvc.perform(get("/api/v1/bills").session(newWorkerSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/inventory").session(newWorkerSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/reports/sales")
                        .param("from", "2026-01-01")
                        .param("to", "2026-01-31")
                        .session(newWorkerSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/staff/employees").session(newWorkerSession))
                .andExpect(status().isForbidden());

        // Owner cannot modify OWNER account via staff user endpoint
        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(patch("/api/v1/staff/users/" + ownerUser.getId())
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", false))))
                .andExpect(status().isBadRequest());

        // Owner disables counter_away -> login fails
        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(patch("/api/v1/staff/users/" + createdUserId)
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        CsrfContext failedLoginCsrf = fetchCsrf(null);
        mockMvc.perform(post("/api/v1/auth/session")
                        .session(failedLoginCsrf.session())
                        .header("X-CSRF-Token", failedLoginCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "counter_away",
                                "password", "ShopAway123!"
                        ))))
                .andExpect(status().isUnauthorized());

        // Owner re-enables and resets password -> login works with new password
        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(patch("/api/v1/staff/users/" + createdUserId)
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("active", true))))
                .andExpect(status().isOk());

        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(post("/api/v1/staff/users/" + createdUserId + "/reset-password")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newPassword", "NewShopPass456!"))))
                .andExpect(status().isOk());

        MockHttpSession resetSession = signIn("counter_away", "NewShopPass456!");
        mockMvc.perform(get("/api/v1/auth/session").session(resetSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ramesh Counter"));
    }

    @Test
    @DisplayName("Owner can manage full employee details, leave records, and payment history with summaries and optimistic locking")
    void ownerManagesEmployeeLeavesAndPayments() throws Exception {
        MockHttpSession ownerSession = signIn("staff_test_owner", "OwnerPass123!");
        CsrfContext csrf = fetchCsrf(ownerSession);

        LocalDate today = LocalDate.now();
        Map<String, Object> createEmp = new LinkedHashMap<>();
        createEmp.put("fullName", "Sneha Patil");
        createEmp.put("phone", "9123456789");
        createEmp.put("alternatePhone", "9988776655");
        createEmp.put("address", "12 MG Road, Pune");
        createEmp.put("designation", "Sales Associate");
        createEmp.put("joiningDate", today.minusYears(1).toString());
        createEmp.put("monthlySalary", "16500.00");
        createEmp.put("idProofType", "Aadhaar");
        createEmp.put("idProofNumber", "XXXX-1234");
        createEmp.put("emergencyContactName", "Anil Patil");
        createEmp.put("emergencyContactPhone", "9000011111");
        createEmp.put("notes", "Handles evening counter");

        MvcResult createResult = mockMvc.perform(post("/api/v1/staff/employees")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createEmp)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Sneha Patil"))
                .andExpect(jsonPath("$.monthlySalary").value("16500.00"))
                .andReturn();

        JsonNode empJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String employeeId = empJson.get("employeeId").asText();
        long version = empJson.get("version").asLong();

        // Stale version update returns 409 STALE_VERSION
        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(patch("/api/v1/staff/employees/" + employeeId)
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "expectedVersion", version + 99,
                                "monthlySalary", "17000.00"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));

        // Record half-day leave (defaults to 0.5) and full-day leave
        csrf = fetchCsrf(ownerSession);
        MvcResult leaveRes = mockMvc.perform(post("/api/v1/staff/employees/" + employeeId + "/leaves")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", today.toString(),
                                "endDate", today.toString(),
                                "leaveType", "HALF_DAY",
                                "reason", "Doctor visit"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leaveDays").value("0.5"))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andReturn();
        String leaveId = objectMapper.readTree(leaveRes.getResponse().getContentAsString()).get("leaveId").asText();

        // Record two payments
        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(post("/api/v1/staff/employees/" + employeeId + "/payments")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "paymentDate", today.toString(),
                                "amount", "16500.00",
                                "paymentType", "SALARY",
                                "paymentMode", "UPI",
                                "salaryPeriod", "Current Month",
                                "referenceNumber", "UTR-9001"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("16500.00"));

        csrf = fetchCsrf(ownerSession);
        MvcResult bonusRes = mockMvc.perform(post("/api/v1/staff/employees/" + employeeId + "/payments")
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "paymentDate", today.toString(),
                                "amount", "1500.00",
                                "paymentType", "BONUS",
                                "paymentMode", "CASH"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String bonusId = objectMapper.readTree(bonusRes.getResponse().getContentAsString()).get("paymentId").asText();

        // Detail endpoint shows aggregated totals
        mockMvc.perform(get("/api/v1/staff/employees/" + employeeId).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalApprovedLeaveDays").value("0.5"))
                .andExpect(jsonPath("$.totalPaidAmount").value("18000.00"))
                .andExpect(jsonPath("$.idProofNumber").value("XXXX-1234"))
                .andExpect(jsonPath("$.emergencyContactName").value("Anil Patil"));

        // Delete bonus & leave works cleanly
        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(delete("/api/v1/staff/employees/" + employeeId + "/payments/" + bonusId)
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token()))
                .andExpect(status().isNoContent());

        csrf = fetchCsrf(ownerSession);
        mockMvc.perform(delete("/api/v1/staff/employees/" + employeeId + "/leaves/" + leaveId)
                        .session(csrf.session())
                        .header("X-CSRF-Token", csrf.token()))
                .andExpect(status().isNoContent());

        MvcResult afterDelete = mockMvc.perform(get("/api/v1/staff/employees/" + employeeId).session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode summaryAfter = objectMapper.readTree(afterDelete.getResponse().getContentAsString());
        assertThat(summaryAfter.get("totalApprovedLeaveDays").asText()).isEqualTo("0.0");
        assertThat(summaryAfter.get("totalPaidAmount").asText()).isEqualTo("16500.00");
    }
}
