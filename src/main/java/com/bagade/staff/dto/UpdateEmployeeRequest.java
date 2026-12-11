package com.bagade.staff.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateEmployeeRequest(
        @NotNull(message = "expectedVersion is required")
        Long expectedVersion,

        @Size(max = 150, message = "Full name must not exceed 150 characters")
        String fullName,

        @Size(max = 30, message = "Phone number must not exceed 30 characters")
        String phone,

        @Size(max = 30, message = "Alternate phone must not exceed 30 characters")
        String alternatePhone,

        @Size(max = 500, message = "Address must not exceed 500 characters")
        String address,

        @Size(max = 100, message = "Designation must not exceed 100 characters")
        String designation,

        LocalDate joiningDate,

        LocalDate leavingDate,

        Boolean clearLeavingDate,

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

        Boolean active
) {}
