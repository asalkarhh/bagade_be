package com.bagade.staff.repository;

import com.bagade.staff.entity.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EmployeeSearchRepository {
    Page<Employee> searchEmployees(String search, Boolean active, Pageable pageable);
}
