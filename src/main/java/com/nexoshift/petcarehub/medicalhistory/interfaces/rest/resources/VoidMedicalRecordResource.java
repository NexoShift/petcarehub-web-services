package com.nexoshift.petcarehub.medicalhistory.interfaces.rest.resources;

import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.MedicalHistoryFieldLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Why the allergy or vaccination is voided (required). */
public record VoidMedicalRecordResource(
    @NotBlank @Size(max = MedicalHistoryFieldLimits.VOID_REASON) String reason) {
}
