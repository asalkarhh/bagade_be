package com.bagade.staff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record CreateEmployeeRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150, message = "Full name must not exceed 150 characters")
        String fullName,

        @NotBlank(message = "Phone number is required")
        @Size(max = 30, message = "Phone number must not exceed 30 characters")
        String phone,

        @Size(max = 30, message = "Alternate phone must not exceed 30 characters")
        String alternatePhone,

        @Size(max = 500, message = "Address must not exceed 500 characters")
        String address,

        @NotBlank(message = "Designation is required")
        @Size(max = 100, message = "Designation must not exceed 100 characters")
        String designation,

        @NotNull(message = "Joining date is required")
        LocalDate joiningDate,

        LocalDate leavingDate,

        @NotBlank(message = "Monthly salary is required")
        String monthlySalary,

        @Size(max = 50, message = "ID proof type must not exceed 50 characters")
        String idProofType,

        @Size(max = 100, message = "ID proof number must not exceed 100 characters")
        String idProofNumber,

        @Size(max = 150, message = "Emergency contact name must not exceed 150 characters")
        String emergencyContactName,

        @Size(max = 30, message = "Emergency contact phone must not exceed 30 characters")
        String emergencyContactPhone,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes,

        Boolean active,

        UUID userAccountId
) {}
