package com.nexoshift.petcarehub.profiles.domain.services;

import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Pet;
import com.nexoshift.petcarehub.profiles.domain.model.commands.ArchivePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.CreatePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.RestorePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.UpdatePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.UpdatePetImageCommand;

import java.util.Optional;

/**
 * Service interface for handling pet commands.
 */
public interface PetCommandService {

    /**
     * Creates a pet profile.
     *
     * @param command the create pet command
     * @return the created pet identifier
     */
    Long handle(CreatePetCommand command);

    /**
     * Updates a pet's profile information.
     *
     * @param command the update pet command
     * @return the updated pet, if found
     */
    Optional<Pet> handle(UpdatePetCommand command);

    /**
     * Updates a pet's profile image.
     *
     * @param command the update pet image command
     * @return the updated pet, if found
     */
    Optional<Pet> handle(UpdatePetImageCommand command);

    /**
     * Archives a pet: it stops counting for the plan limit and keeps its history.
     *
     * @param command the archive pet command
     * @return the archived pet
     */
    Optional<Pet> handle(ArchivePetCommand command);

    /**
     * Restores an archived pet, if the plan allows one more active pet.
     *
     * @param command the restore pet command
     * @return the restored pet
     */
    Optional<Pet> handle(RestorePetCommand command);
}
