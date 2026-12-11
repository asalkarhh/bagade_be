package com.bagade.staff.repository;

import com.bagade.staff.entity.Employee;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, UUID>, EmployeeSearchRepository {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Employee e WHERE e.id = :id")
    Optional<Employee> findByIdForUpdate(@Param("id") UUID id);

    Optional<Employee> findByUserAccountId(UUID userAccountId);

    List<Employee> findByUserAccountIdIn(Collection<UUID> userAccountIds);

    List<Employee> findAllByOrderByActiveDescFullNameAsc();
}
