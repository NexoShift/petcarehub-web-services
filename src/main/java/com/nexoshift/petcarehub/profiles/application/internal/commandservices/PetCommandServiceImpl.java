package com.nexoshift.petcarehub.profiles.application.internal.commandservices;

import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.IamExternalService;
import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.SubscriptionsExternalService;
import com.nexoshift.petcarehub.profiles.domain.exceptions.PetNotFoundException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.PetOwnerNotFoundException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.ProfileOperationNotAllowedException;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Pet;
import com.nexoshift.petcarehub.profiles.domain.model.commands.ArchivePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.CreatePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.RestorePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.UpdatePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.UpdatePetImageCommand;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.OwnerId;
import com.nexoshift.petcarehub.profiles.domain.services.PetCommandService;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.PetOwnerRepository;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.PetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Implementation of the pet command service.
 * Handles the creation and updating of pet profiles.
 *
 * @see PetCommandService
 * @see PetRepository
 */
@Service
public class PetCommandServiceImpl implements PetCommandService {

    private final PetRepository petRepository;
    private final PetOwnerRepository petOwnerRepository;
    private final IamExternalService iamExternalService;
    private final SubscriptionsExternalService subscriptionsExternalService;

    /**
     * Constructs a pet command service.
     *
     * @param petRepository the pet repository
     * @param petOwnerRepository the pet owner repository
     * @param iamExternalService the Iam External service
     * @param subscriptionsExternalService the Subscriptions External service
     */
    public PetCommandServiceImpl(
            PetRepository petRepository,
            PetOwnerRepository petOwnerRepository,
            IamExternalService iamExternalService,
            SubscriptionsExternalService subscriptionsExternalService) {

        this.petRepository = petRepository;
        this.petOwnerRepository = petOwnerRepository;
        this.iamExternalService = iamExternalService;
        this.subscriptionsExternalService = subscriptionsExternalService;
    }

    /**
     * Creates a pet profile associated with an existing pet owner.
     *
     * @param command the create pet command
     * <p>
     *     The owner's account needs an active subscription and the plan
     *     must allow one more pet.
     * </p>
     *
     * @return the created pet identifier
     */
    @Override
    @Transactional
    public Long handle(CreatePetCommand command) {

        var petOwner = petOwnerRepository.findById(command.ownerId())
                .orElseThrow(() ->
                        new PetOwnerNotFoundException(command.ownerId()));

        var authenticatedUserId = iamExternalService.fetchAuthenticatedUserId();

        if (!petOwner.getUserId().userId().equals(authenticatedUserId)) {
            throw new ProfileOperationNotAllowedException(
                    "You cannot register a pet for another owner");
        }

        // Lock the subscription before counting, so two requests cannot pass the limit together.
        var accountId = iamExternalService.fetchAccountIdByUserId(authenticatedUserId);
        subscriptionsExternalService.lockActiveSubscription(accountId);
        // Archived pets do not count for the plan limit.
        var registeredPets = petRepository.countActiveByOwnerId(new OwnerId(petOwner.getId()));
        subscriptionsExternalService.ensurePetRegistrationAllowed(accountId, registeredPets);

        var pet = new Pet(command);

        var savedPet = petRepository.save(pet);

        return savedPet.getId();
    }

    /**
     * Updates a pet's profile information.
     *
     * @param command the update pet command
     * @return the updated pet
     */
    @Override
    public Optional<Pet> handle(UpdatePetCommand command) {

        var pet = petRepository.findById(command.petId())
                .orElseThrow(() ->
                        new PetNotFoundException(command.petId()));

        var petOwner = petOwnerRepository.findById(pet.getOwnerId().ownerId())
                .orElseThrow(() -> new PetOwnerNotFoundException(pet.getOwnerId().ownerId()));

        var authenticatedUserId = iamExternalService.fetchAuthenticatedUserId();

        if (!petOwner.getUserId().userId().equals(authenticatedUserId)) {
            throw new ProfileOperationNotAllowedException(
                    "You cannot update another owner's pet");
        }

        pet.updateProfile(
                command.name(),
                command.species(),
                command.breed(),
                command.birthDate(),
                command.sex()
        );

        return Optional.of(petRepository.save(pet));
    }

    /**
     * Updates a pet's profile image.
     *
     * @param command the update pet image command
     * @return the updated pet
     */
    @Override
    public Optional<Pet> handle(UpdatePetImageCommand command) {

        var pet = petRepository.findById(command.petId())
                .orElseThrow(() ->
                        new PetNotFoundException(command.petId()));

        var petOwner = petOwnerRepository.findById(
                        pet.getOwnerId().ownerId())
                .orElseThrow(() ->
                        new PetOwnerNotFoundException(
                                pet.getOwnerId().ownerId()));

        var authenticatedUserId = iamExternalService.fetchAuthenticatedUserId();

        if (!petOwner.getUserId().userId().equals(authenticatedUserId)) {
            throw new ProfileOperationNotAllowedException(
                    "You cannot update another owner's pet image");
        }

        pet.updateProfileImage(command.profileImageKey());

        return Optional.of(petRepository.save(pet));
    }

    /**
     * Archives a pet of the authenticated owner. It frees its place in the plan and keeps all
     * its history. Only the owner can do it.
     */
    @Override
    @Transactional
    public Optional<Pet> handle(ArchivePetCommand command) {

        var pet = findPetOfAuthenticatedOwner(command.petId(),
                "You cannot archive another owner's pet");

        pet.archive();

        return Optional.of(petRepository.save(pet));
    }

    /**
     * Restores an archived pet of the authenticated owner. It counts again for the plan, so the
     * subscription must be active and allow one more pet (403 / 409).
     */
    @Override
    @Transactional
    public Optional<Pet> handle(RestorePetCommand command) {

        var pet = findPetOfAuthenticatedOwner(command.petId(),
                "You cannot restore another owner's pet");

        if (pet.isArchived()) {
            var accountId = iamExternalService.fetchAccountIdByUserId(
                    iamExternalService.fetchAuthenticatedUserId());
            subscriptionsExternalService.lockActiveSubscription(accountId);
            var activePets = petRepository.countActiveByOwnerId(pet.getOwnerId());
            subscriptionsExternalService.ensurePetRegistrationAllowed(accountId, activePets);
        }

        pet.restore();

        return Optional.of(petRepository.save(pet));
    }

    private Pet findPetOfAuthenticatedOwner(Long petId, String forbiddenMessage) {

        var pet = petRepository.findById(petId)
                .orElseThrow(() -> new PetNotFoundException(petId));

        var petOwner = petOwnerRepository.findById(pet.getOwnerId().ownerId())
                .orElseThrow(() -> new PetOwnerNotFoundException(pet.getOwnerId().ownerId()));

        if (!petOwner.getUserId().userId().equals(iamExternalService.fetchAuthenticatedUserId())) {
            throw new ProfileOperationNotAllowedException(forbiddenMessage);
        }

        return pet;
    }
}
