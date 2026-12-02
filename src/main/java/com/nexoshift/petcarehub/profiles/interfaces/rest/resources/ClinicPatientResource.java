package com.nexoshift.petcarehub.profiles.interfaces.rest.resources;

import java.time.Instant;

/**
 * Resource representing a clinic patient registration.
 *
 * @param id the clinic patient identifier
 * @param clinicId the clinic identifier
 * @param petId the pet identifier
 * @param registeredAt the registration timestamp
 * @param dischargedAt when the clinic discharged the patient, null while active
 * @param dischargeReason why it was discharged (optional)
 */
public record ClinicPatientResource(
        Long id,
        Long clinicId,
        Long petId,
        Instant registeredAt,
        Instant dischargedAt,
        String dischargeReason
) {
}
