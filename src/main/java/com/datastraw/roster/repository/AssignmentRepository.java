package com.datastraw.roster.repository;

import com.datastraw.roster.entity.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

  /** Every assignment with employee, process and brand loaded in one query. */
  @Query("""
      select a from Assignment a
      join fetch a.employee e
      join fetch a.process p
      join fetch p.brand
      order by p.id, a.primary desc, e.id
      """)
  List<Assignment> findAllWithDetails();

  @Query("""
      select a from Assignment a
      join fetch a.employee
      join fetch a.process p
      join fetch p.brand
      where p.id = :processId
      """)
  List<Assignment> findByProcessIdWithDetails(@Param("processId") Long processId);

  List<Assignment> findByEmployeeId(Long employeeId);

  boolean existsByEmployeeIdAndProcessId(Long employeeId, Long processId);

  boolean existsByProcessId(Long processId);
}