package com.nexoshift.petcarehub.profiles.interfaces.acl;

/**
 * Read-only view of a veterinarian for other bounded contexts (who signs a clinical report).
 *
 * @param veterinarianId the veterinarian profile identifier
 * @param userId the IAM user identifier
 * @param clinicId the clinic where the veterinarian works
 * @param firstName the veterinarian's first name
 * @param lastName the veterinarian's last name
 * @param licenseNumber the professional license (CMVP)
 * @param specialty the veterinarian's specialty
 */
public record VeterinarianSnapshot(
        Long veterinarianId,
        Long userId,
        Long clinicId,
        String firstName,
        String lastName,
        String licenseNumber,
        String specialty
) {
}
