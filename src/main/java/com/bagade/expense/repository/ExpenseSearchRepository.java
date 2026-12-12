package com.bagade.expense.repository;

import com.bagade.expense.entity.Expense;
import com.bagade.expense.entity.ExpenseRelatedToType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface ExpenseSearchRepository {

    Page<Expense> searchExpenses(
            LocalDate from,
            LocalDate to,
            String normalizedCategory,
            ExpenseRelatedToType relatedToType,
            UUID createdBy,
            Pageable pageable
    );
}
