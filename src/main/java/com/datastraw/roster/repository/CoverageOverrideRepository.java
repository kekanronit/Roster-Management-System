package com.datastraw.roster.repository;

import com.datastraw.roster.entity.CoverageOverride;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface CoverageOverrideRepository extends JpaRepository<CoverageOverride, Long> {

  @Query("""
      select o from CoverageOverride o
      join fetch o.process p
      join fetch p.brand
      order by o.date, o.id
      """)
  List<CoverageOverride> findAllWithDetails();

  @Query("""
      select o from CoverageOverride o
      join fetch o.process p
      join fetch p.brand
      where o.date between :from and :to
      """)
  List<CoverageOverride> findBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

  boolean existsByProcessId(Long processId);

  boolean existsByProcessIdAndDate(Long processId, LocalDate date);

  boolean existsByProcessIdAndDateAndIdNot(Long processId, LocalDate date, Long id);
}