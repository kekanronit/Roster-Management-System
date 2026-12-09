package com.datastraw.roster.repository;

import com.datastraw.roster.entity.RosterEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RosterEntryRepository extends JpaRepository<RosterEntry, Long> {

  @Query("""
      select r from RosterEntry r
      join fetch r.employee
      where r.roster.id = :rosterId
      order by r.employee.id, r.date
      """)
  List<RosterEntry> findByRosterIdWithEmployee(@Param("rosterId") Long rosterId);

  /** Bulk delete: runs immediately, before any new rows are inserted. */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from RosterEntry r where r.roster.id = :rosterId")
  void deleteByRosterId(@Param("rosterId") Long rosterId);
}