package com.nexoshift.petcarehub.clinicalattention.domain.model.queries;

/** Internal (facade): the CREATED or IN_PROGRESS consultations of a pet. No permission check. */
public record GetOpenClinicalConsultationsByPetIdQuery(Long petId) {

  public GetOpenClinicalConsultationsByPetIdQuery {
    if (petId == null || petId <= 0) {
      throw new IllegalArgumentException("Pet id must be greater than zero");
    }
  }
}
