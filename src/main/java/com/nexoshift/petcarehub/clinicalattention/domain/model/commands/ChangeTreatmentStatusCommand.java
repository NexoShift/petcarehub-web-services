package com.nexoshift.petcarehub.clinicalattention.domain.model.commands;

import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.ClinicalFieldLimits;
import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.TreatmentStatus;

/**
 * Completes or suspends a treatment. The reason is optional to complete and required to
 * suspend.
 */
public record ChangeTreatmentStatusCommand(
    Long consultationId, Long treatmentId, Long requesterUserId, TreatmentStatus newStatus,
    String reason) {

  public ChangeTreatmentStatusCommand {
    CommandValidation.requiredId(consultationId, "Consultation id");
    CommandValidation.requiredId(treatmentId, "Treatment id");
    CommandValidation.requiredId(requesterUserId, "Requester user id");
    if (newStatus != TreatmentStatus.COMPLETED && newStatus != TreatmentStatus.SUSPENDED) {
      throw new IllegalArgumentException("A treatment can only be COMPLETED or SUSPENDED");
    }
    reason = newStatus == TreatmentStatus.SUSPENDED
        ? CommandValidation.requiredText(reason, ClinicalFieldLimits.TREATMENT_STATUS_REASON,
            "Suspension reason")
        : CommandValidation.optionalText(reason, ClinicalFieldLimits.TREATMENT_STATUS_REASON,
            "Reason");
  }
}
