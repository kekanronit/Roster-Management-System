package com.datastraw.roster.repository;

import com.datastraw.roster.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

  List<Employee> findByActiveTrue();

  /**
   * Employees with their pod loaded (avoids lazy-loading errors outside a
   * transaction).
   */
  @Query("select e from Employee e left join fetch e.pod order by e.id")
  List<Employee> findAllWithPod();
}