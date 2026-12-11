package com.bagade.staff.repository;

import com.bagade.catalog.util.CatalogValues;
import com.bagade.staff.entity.Employee;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
public class EmployeeSearchRepositoryImpl implements EmployeeSearchRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<Employee> searchEmployees(String search, Boolean active, Pageable pageable) {
        List<String> predicates = new ArrayList<>();
        String likePattern = CatalogValues.buildLikePattern(search);

        if (active != null) {
            predicates.add("e.active = :active");
        }
        if (likePattern != null) {
            predicates.add(
                    "(LOWER(e.fullName) LIKE :likePattern ESCAPE '!' " +
                    "OR LOWER(e.phone) LIKE :likePattern ESCAPE '!' " +
                    "OR LOWER(e.designation) LIKE :likePattern ESCAPE '!')"
            );
        }

        String whereClause = predicates.isEmpty() ? "" : " WHERE " + String.join(" AND ", predicates);

        TypedQuery<Long> countQuery = entityManager.createQuery(
                "SELECT COUNT(e.id) FROM Employee e" + whereClause,
                Long.class
        );
        bind(countQuery, active, likePattern);
        long total = countQuery.getSingleResult();

        if (total == 0 || pageable.getOffset() >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }

        TypedQuery<Employee> dataQuery = entityManager.createQuery(
                "SELECT e FROM Employee e" + whereClause + " ORDER BY e.active DESC, LOWER(e.fullName) ASC, e.id ASC",
                Employee.class
        );
        bind(dataQuery, active, likePattern);
        dataQuery.setFirstResult((int) pageable.getOffset());
        dataQuery.setMaxResults(pageable.getPageSize());

        return new PageImpl<>(dataQuery.getResultList(), pageable, total);
    }

    private void bind(TypedQuery<?> query, Boolean active, String likePattern) {
        if (active != null) {
            query.setParameter("active", active);
        }
        if (likePattern != null) {
            query.setParameter("likePattern", likePattern);
        }
    }
}
