package com.nexoshift.petcarehub.profiles.domain.model.commands;

import com.nexoshift.petcarehub.profiles.domain.model.aggregates.ClinicPatient;

/** The clinic ends its relationship with a patient. The reason is optional. */
public record DischargeClinicPatientCommand(
        Long clinicId,
        Long petId,
        String reason
) {
    public DischargeClinicPatientCommand {
        if (clinicId == null || clinicId <= 0) {
            throw new IllegalArgumentException("Clinic ID must be a positive number");
        }
        if (petId == null || petId <= 0) {
            throw new IllegalArgumentException("Pet ID must be a positive number");
        }
        if (reason != null && reason.trim().length() > ClinicPatient.DISCHARGE_REASON_MAX_LENGTH) {
            throw new IllegalArgumentException("Discharge reason must have at most "
                    + ClinicPatient.DISCHARGE_REASON_MAX_LENGTH + " characters");
        }
    }
}
