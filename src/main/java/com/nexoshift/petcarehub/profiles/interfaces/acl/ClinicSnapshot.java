package com.nexoshift.petcarehub.profiles.interfaces.acl;

/**
 * Read-only view of a clinic for other bounded contexts (used in the clinical report header).
 *
 * @param clinicId the clinic identifier
 * @param name the clinic's name
 * @param ruc the clinic's RUC
 * @param address the clinic's address
 * @param phoneNumber the clinic's phone number
 */
public record ClinicSnapshot(
        Long clinicId,
        String name,
        String ruc,
        String address,
        String phoneNumber
) {
}
