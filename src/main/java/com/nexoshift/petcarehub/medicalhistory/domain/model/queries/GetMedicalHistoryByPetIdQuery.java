package com.nexoshift.petcarehub.medicalhistory.domain.model.queries;

/**
 * The history of a pet as the requester may see it.
 *
 * @param includeVoided true to also get the voided allergies and vaccinations (audit)
 */
public record GetMedicalHistoryByPetIdQuery(Long petId, Long requesterUserId,
                                            boolean includeVoided) {

  public GetMedicalHistoryByPetIdQuery(Long petId, Long requesterUserId) {
    this(petId, requesterUserId, false);
  }
}
