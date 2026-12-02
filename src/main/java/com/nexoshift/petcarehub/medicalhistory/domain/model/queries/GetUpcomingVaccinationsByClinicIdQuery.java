package com.nexoshift.petcarehub.medicalhistory.domain.model.queries;

/**
 * Boosters due in the next {@code days} days (overdue included) of the vaccines applied in a
 * clinic, for its current patients. Only a veterinarian of that clinic.
 */
public record GetUpcomingVaccinationsByClinicIdQuery(Long clinicId, Long requesterUserId,
                                                      int days) {

  public GetUpcomingVaccinationsByClinicIdQuery {
    if (clinicId == null || clinicId <= 0) {
      throw new IllegalArgumentException("Clinic id must be greater than zero");
    }
    UpcomingVaccinationsWindow.validate(days);
  }
}
