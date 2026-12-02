package com.nexoshift.petcarehub.profiles.interfaces.rest.resources;

import com.nexoshift.petcarehub.profiles.domain.model.aggregates.ClinicPatient;
import jakarta.validation.constraints.Size;

/**
 * Optional body to discharge a patient.
 *
 * @param reason why the clinic discharges the patient (optional)
 */
public record DischargeClinicPatientResource(
        @Size(max = ClinicPatient.DISCHARGE_REASON_MAX_LENGTH) String reason
) {
}
