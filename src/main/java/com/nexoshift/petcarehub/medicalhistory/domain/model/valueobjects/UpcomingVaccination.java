package com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects;

import com.nexoshift.petcarehub.medicalhistory.domain.model.entities.VaccinationRecord;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * A booster that is due soon (or already overdue): the latest dose of a vaccine of a pet, with
 * its {@code nextDoseOn}.
 */
public record UpcomingVaccination(Long petId, VaccinationRecord vaccination) {

  public LocalDate dueOn() {
    return vaccination.getNextDoseOn();
  }

  /** Negative when the booster is overdue. */
  public long daysUntilDue(LocalDate today) {
    return ChronoUnit.DAYS.between(today, dueOn());
  }

  public boolean isOverdue(LocalDate today) {
    return dueOn().isBefore(today);
  }
}
