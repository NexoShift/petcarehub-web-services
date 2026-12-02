package com.nexoshift.petcarehub.medicalhistory.domain.model.commands;

import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.MedicalHistoryFieldLimits;

/** Voids a allergy entered by mistake. The reason is required. */
public record VoidAllergyCommand(Long petId, Long allergyId, Long requesterUserId, String reason) {

  public VoidAllergyCommand {
    TextValidation.requiredId(petId, "Pet id");
    TextValidation.requiredId(allergyId, "Allergy id");
    TextValidation.requiredId(requesterUserId, "Requester user id");
    reason = TextValidation.requiredText(reason, MedicalHistoryFieldLimits.VOID_REASON, "Reason");
  }
}
