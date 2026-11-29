package com.nexoshift.petcarehub.profiles.interfaces.acl;

/**
 * Contact data of a pet owner for documents the clinic hands to the owner (clinical report).
 * It must never be sent to an LLM: prompts use {@link PetProfileSnapshot} only.
 *
 * @param petOwnerId the pet owner identifier
 * @param firstName the owner's first name
 * @param lastName the owner's last name
 * @param email the owner's e-mail
 * @param phoneNumber the owner's phone number
 */
public record PetOwnerSnapshot(
        Long petOwnerId,
        String firstName,
        String lastName,
        String email,
        String phoneNumber
) {
}
