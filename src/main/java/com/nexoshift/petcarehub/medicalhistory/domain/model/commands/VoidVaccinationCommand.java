package com.nexoshift.petcarehub.medicalhistory.domain.model.commands;

import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.MedicalHistoryFieldLimits;

/** Voids a vaccination entered by mistake. The reason is required. */
public record VoidVaccinationCommand(Long petId, Long vaccinationId, Long requesterUserId, String reason) {

  public VoidVaccinationCommand {
    TextValidation.requiredId(petId, "Pet id");
    TextValidation.requiredId(vaccinationId, "Vaccination id");
    TextValidation.requiredId(requesterUserId, "Requester user id");
    reason = TextValidation.requiredText(reason, MedicalHistoryFieldLimits.VOID_REASON, "Reason");
  }
}
