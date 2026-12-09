package com.datastraw.roster.repository;

import com.datastraw.roster.entity.LeaveRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface LeaveRecordRepository extends JpaRepository<LeaveRecord, Long> {

  @Query("""
      select l from LeaveRecord l
      join fetch l.employee
      order by l.startDate, l.id
      """)
  List<LeaveRecord> findAllWithEmployee();

  @Query("""
      select l from LeaveRecord l
      join fetch l.employee
      where l.employee.id = :employeeId
      order by l.startDate, l.id
      """)
  List<LeaveRecord> findByEmployeeIdWithEmployee(@Param("employeeId") Long employeeId);

  @Query("""
      select l from LeaveRecord l
      where l.employee.id = :employeeId
        and l.id <> :excludeId
        and l.startDate <= :endDate
        and l.endDate >= :startDate
      """)
  List<LeaveRecord> findOverlappingForEmployee(
      @Param("employeeId") Long employeeId,
      @Param("excludeId") Long excludeId,
      @Param("startDate") LocalDate startDate,
      @Param("endDate") LocalDate endDate);

  /** All leaves / comp-offs that touch the date range [from, to]. */
  @Query("""
      select l from LeaveRecord l
      join fetch l.employee
      where l.startDate <= :to and l.endDate >= :from
      """)
  List<LeaveRecord> findOverlapping(@Param("from") LocalDate from, @Param("to") LocalDate to);
}