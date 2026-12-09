package com.datastraw.roster.repository;

import com.datastraw.roster.entity.CoverAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CoverAssignmentRepository extends JpaRepository<CoverAssignment, Long> {

  @Query("""
      select c from CoverAssignment c
      join fetch c.employee
      join fetch c.process p
      join fetch p.brand
      where c.roster.id = :rosterId
      """)
  List<CoverAssignment> findByRosterIdWithDetails(@Param("rosterId") Long rosterId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from CoverAssignment c where c.roster.id = :rosterId")
  void deleteByRosterId(@Param("rosterId") Long rosterId);

  boolean existsByProcessId(Long processId);

  boolean existsByProcessIdAndEmployeeId(Long processId, Long employeeId);
}