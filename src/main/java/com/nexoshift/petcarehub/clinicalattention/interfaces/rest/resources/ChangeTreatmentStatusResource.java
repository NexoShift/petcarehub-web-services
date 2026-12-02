package com.nexoshift.petcarehub.clinicalattention.interfaces.rest.resources;

import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.ClinicalFieldLimits;
import jakarta.validation.constraints.Size;

/** Body of complete / suspend treatment. The reason is optional to complete, required to suspend. */
public record ChangeTreatmentStatusResource(
    @Size(max = ClinicalFieldLimits.TREATMENT_STATUS_REASON) String reason) {
}
