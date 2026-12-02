package com.nexoshift.petcarehub.clinicalattention.domain.model.queries;

import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.ConsultationStatus;

/**
 * Agenda of a clinic: its consultations, newest first, optionally filtered by status. Only a
 * veterinarian of that clinic can ask for it.
 *
 * @param status null means every status
 */
public record GetClinicalConsultationsByClinicIdQuery(
    Long clinicId, ConsultationStatus status, Long requesterUserId) {

  public GetClinicalConsultationsByClinicIdQuery {
    if (clinicId == null || clinicId <= 0) {
      throw new IllegalArgumentException("Clinic id must be greater than zero");
    }
    if (requesterUserId == null || requesterUserId <= 0) {
      throw new IllegalArgumentException("Requester user id must be greater than zero");
    }
  }
}
