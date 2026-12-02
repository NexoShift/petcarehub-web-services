package com.nexoshift.petcarehub.medicalhistory.domain.model.queries;

/**
 * Boosters of a pet due in the next {@code days} days (overdue included). Same access as the
 * medical history.
 */
public record GetUpcomingVaccinationsByPetIdQuery(Long petId, Long requesterUserId, int days) {

  public GetUpcomingVaccinationsByPetIdQuery {
    UpcomingVaccinationsWindow.validate(days);
  }
}
