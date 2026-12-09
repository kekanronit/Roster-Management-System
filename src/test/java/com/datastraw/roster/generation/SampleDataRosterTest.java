package com.datastraw.roster.generation;

import com.datastraw.roster.enums.EntryStatus;
import com.datastraw.roster.logic.CoverageCalculator;
import com.datastraw.roster.validation.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end check on the real sample data (32 employees, 20 brands, 5 pods):
 * December 2026 must come out with no mandatory problem, and the "change" demo
 * (Riya, the only resource of GlowSkin, takes leave 14-16 Dec) must create gaps
 * that get covered.
 */
class SampleDataRosterTest {

  private final CoverageCalculator calc = new CoverageCalculator();
  private final RosterGenerator generator = new RosterGenerator(calc);
  private final RosterValidator validator = new RosterValidator(calc);

  private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
  private static final LocalDate TO = LocalDate.of(2026, 12, 31);

  private record Outcome(GenerationResult gen, ValidationResult val) {
  }

  private Outcome generate(SampleDataset s) {
    GenerationResult g = generator.generate(
        new GenerationInput(s.employees, s.processes, s.assignments, FROM, TO, List.of()), s.context);
    ValidationResult v = validator.validate(
        new RosterData(s.employees, s.processes, s.assignments, g.entries(), g.covers(), FROM, TO), s.context);
    return new Outcome(g, v);
  }

  @Test
  void decemberHasNoMandatoryIssues() {
    Outcome o = generate(new SampleDataset(List.of()));
    o.val().issues().stream().filter(i -> i.severity() == Severity.MANDATORY)
        .forEach(i -> System.out.println("MANDATORY: " + i.message()));
    o.gen().conflicts().forEach(c -> System.out.println("CONFLICT: " + c.message()));
    System.out.println("entries=" + o.gen().entries().size() + " covers=" + o.gen().covers().size()
        + " mandatory=" + o.val().mandatoryCount() + " preference=" + o.val().preferenceCount());
    assertEquals(32 * 31, o.gen().entries().size());
    assertEquals(0, o.val().mandatoryCount());
    assertEquals(0, o.gen().conflicts().size());
    assertTrue(o.val().canPublish());
  }

  @Test
  void riyaLeaveIsCoveredByABackup() {
    SampleDataset s = new SampleDataset(
        java.util.Collections.singletonList(new String[] { "1", "2026-12-14", "2026-12-16", "LEAVE" }));
    Outcome o = generate(s);
    long riyaLeaveDays = o.gen().entries().stream()
        .filter(e -> e.getEmployee().getId() == 1L && e.getStatus() == EntryStatus.LEAVE
            && e.getDate().getDayOfMonth() >= 14 && e.getDate().getDayOfMonth() <= 16)
        .count();
    assertEquals(3, riyaLeaveDays);
    long glowSkinCovers = o.gen().covers().stream()
        .filter(
            c -> c.getProcess().getId() == 1L && c.getDate().getDayOfMonth() >= 14 && c.getDate().getDayOfMonth() <= 16)
        .count();
    assertEquals(3, glowSkinCovers);
    assertEquals(0, o.val().mandatoryCount());
  }
}