package com.nexoshift.petcarehub.profiles.interfaces.acl;

import java.util.Optional;

/**
 * Facade exposing profile information to other bounded contexts.
 */
public interface ProfileContextFacade {

    /**
     * Checks whether a pet exists.
     *
     * @param petId the pet identifier
     * @return true if the pet exists
     */
    boolean existsPet(Long petId);

    /**
     * Checks whether a pet exists and is not archived. New consultations and patient
     * registrations need an active pet; the history of an archived pet can still be read.
     *
     * @param petId the pet identifier
     * @return true if the pet exists and is active
     */
    boolean isPetActive(Long petId);

    /**
     * Called by IAM before an inactive member is activated again: if the user has a
     * veterinarian profile, the clinic plan must have a free seat (403 without an active
     * subscription, 409 when every seat is taken).
     *
     * @param userId the IAM user identifier
     */
    void ensureVeterinarianSeatForReactivation(Long userId);

    /**
     * Retrieves the basic profile of a pet (name, species, breed, sex and birth date).
     *
     * @param petId the pet identifier
     * @return the pet snapshot, or empty if the pet does not exist
     */
    Optional<PetProfileSnapshot> fetchPetProfileSnapshot(Long petId);

    /**
     * Retrieves the owner of a pet with contact data, for the clinical report.
     * Not for LLM prompts.
     *
     * @param petId the pet identifier
     * @return the owner snapshot, or empty if the pet or its owner does not exist
     */
    Optional<PetOwnerSnapshot> fetchPetOwnerSnapshotByPetId(Long petId);

    /**
     * Retrieves the veterinarian profile of an IAM user.
     *
     * @param userId the IAM user identifier
     * @return the veterinarian snapshot, or empty if the user has no veterinarian profile
     */
    Optional<VeterinarianSnapshot> fetchVeterinarianSnapshotByUserId(Long userId);

    /**
     * Retrieves the public data of a clinic (name, RUC, address and phone).
     *
     * @param clinicId the clinic identifier
     * @return the clinic snapshot, or empty if the clinic does not exist
     */
    Optional<ClinicSnapshot> fetchClinicSnapshot(Long clinicId);

    /**
     * Retrieves the owner identifier of a pet.
     *
     * @param petId the pet identifier
     * @return the owner identifier, or zero if not found
     */
    Long fetchPetOwnerIdByPetId(Long petId);

    /**
     * Retrieves a pet identifier by its unique code.
     *
     * @param petCode the pet identification code
     * @return the pet identifier, or zero if not found
     */
    Long fetchPetIdByPetCode(String petCode);

    /**
     * Checks whether a pet owner exists.
     *
     * @param petOwnerId the pet owner identifier
     * @return true if the pet owner exists
     */
    boolean existsPetOwner(Long petOwnerId);

    /**
     * Retrieves the IAM user identifier of a pet owner.
     *
     * @param petOwnerId the pet owner identifier
     * @return the user identifier, or zero if not found
     */
    Long fetchUserIdByPetOwnerId(Long petOwnerId);

    /**
     * Checks whether a clinic exists.
     *
     * @param clinicId the clinic identifier
     * @return true if the clinic exists
     */
    boolean existsClinic(Long clinicId);

    /**
     * Retrieves the IAM account identifier of a clinic.
     *
     * @param clinicId the clinic identifier
     * @return the account identifier, or zero if not found
     */
    Long fetchAccountIdByClinicId(Long clinicId);

    /**
     * Checks whether a veterinarian exists.
     *
     * @param veterinarianId the veterinarian identifier
     * @return true if the veterinarian exists
     */
    boolean existsVeterinarian(Long veterinarianId);

    /**
     * Retrieves the clinic identifier of a veterinarian.
     *
     * @param veterinarianId the veterinarian identifier
     * @return the clinic identifier, or zero if not found
     */
    Long fetchClinicIdByVeterinarianId(Long veterinarianId);

    /**
     * Retrieves the veterinarian profile identifier of an IAM user.
     * <p>
     * Lo usan Clinical Attention y AI Assistance: el token JWT trae el userId de IAM,
     * pero las consultas guardan el id del perfil del veterinario (tabla veterinarians).
     *
     * @param userId the IAM user identifier (the authenticated user)
     * @return the veterinarian identifier, or zero if the user has no veterinarian profile
     */
    Long fetchVeterinarianIdByUserId(Long userId);

    /**
     * Retrieves the IAM user identifier of a veterinarian.
     *
     * @param veterinarianId the veterinarian identifier
     * @return the user identifier, or zero if not found
     */
    Long fetchUserIdByVeterinarianId(Long veterinarianId);

    /**
     * Checks whether a consulting room is active in a clinic.
     *
     * @param clinicId the clinic identifier
     * @param consultingRoomId the consulting room identifier
     * @return true if the consulting room belongs to the clinic and is active
     */
    boolean existsActiveConsultingRoom(
            Long clinicId,
            Long consultingRoomId
    );

    /**
     * Checks whether a pet is registered as a patient of a clinic.
     *
     * @param clinicId the clinic identifier
     * @param petId the pet identifier
     * @return true if the pet is registered in the clinic
     */
    boolean isPetPatientOfClinic(Long clinicId, Long petId);

    /**
     * Checks whether a clinic may see what OTHER clinics recorded about a pet.
     * True only while the pet is its patient and the owner's access grant is active.
     * Without it, the clinic sees only its own records.
     *
     * @param clinicId the clinic identifier
     * @param petId the pet identifier
     * @return true while the owner's grant is active
     */
    boolean hasActiveHistoryAccess(Long clinicId, Long petId);
}
