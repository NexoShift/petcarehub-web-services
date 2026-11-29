package com.nexoshift.petcarehub.profiles.interfaces.rest.controllers;

import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.storage.ProfileImageStorageService;
import com.nexoshift.petcarehub.profiles.domain.exceptions.PetNotFoundException;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Pet;
import com.nexoshift.petcarehub.profiles.domain.model.commands.ArchivePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.RestorePetCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.UpdatePetImageCommand;
import com.nexoshift.petcarehub.profiles.domain.model.queries.GetPetByCodeQuery;
import com.nexoshift.petcarehub.profiles.domain.model.queries.GetPetByIdQuery;
import com.nexoshift.petcarehub.profiles.domain.services.PetCommandService;
import com.nexoshift.petcarehub.profiles.domain.services.PetQueryService;
import com.nexoshift.petcarehub.profiles.interfaces.rest.resources.CreatePetResource;
import com.nexoshift.petcarehub.profiles.interfaces.rest.resources.PetResource;
import com.nexoshift.petcarehub.profiles.interfaces.rest.resources.PetSearchResource;
import com.nexoshift.petcarehub.profiles.interfaces.rest.resources.UpdatePetResource;
import com.nexoshift.petcarehub.profiles.interfaces.rest.transform.CreatePetCommandFromResourceAssembler;
import com.nexoshift.petcarehub.profiles.interfaces.rest.transform.PetResourceFromEntityAssembler;
import com.nexoshift.petcarehub.profiles.interfaces.rest.transform.PetSearchResourceFromEntityAssembler;
import com.nexoshift.petcarehub.profiles.interfaces.rest.transform.UpdatePetCommandFromResourceAssembler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;

/**
 * REST controller for managing pet profiles.
 */
@RestController
@RequestMapping(value = "/api/v1/pets", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Pets", description = "Available Pet Endpoints")
public class PetController {

    private static final String IMAGE_FOLDER = "profiles/pets";

    private final PetCommandService petCommandService;
    private final PetQueryService petQueryService;
    private final ProfileImageStorageService profileImageStorageService;

    /**
     * Constructs the pet controller.
     *
     * @param petCommandService the pet command service
     * @param petQueryService the pet query service
     * @param profileImageStorageService the image storage service
     */
    public PetController(
            PetCommandService petCommandService,
            PetQueryService petQueryService,
            ProfileImageStorageService profileImageStorageService) {

        this.petCommandService = petCommandService;
        this.petQueryService = petQueryService;
        this.profileImageStorageService = profileImageStorageService;
    }

    /**
     * Creates a new pet with an optional profile image.
     *
     * @param resource the create pet resource
     * @return the created pet resource
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Create a pet",
            description = "Create a pet profile with an optional image"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Pet created"),
            @ApiResponse(responseCode = "400", description = "Invalid input"),
            @ApiResponse(responseCode = "404", description = "Pet owner not found")
    })
    public ResponseEntity<PetResource> createPet(
            @ModelAttribute CreatePetResource resource) {

        var profileImageKey = profileImageStorageService.upload(
                resource.image(),
                IMAGE_FOLDER
        );

        Long petId;

        try {
            var createPetCommand = CreatePetCommandFromResourceAssembler
                    .toCommandFromResource(resource, profileImageKey);

            petId = petCommandService.handle(createPetCommand);

        } catch (RuntimeException e) {
            if (profileImageKey != null) {
                try {
                    profileImageStorageService.delete(profileImageKey);
                } catch (RuntimeException cleanupError) {
                    e.addSuppressed(cleanupError);
                }
            }
            throw e;
        }

        if (petId == null || petId == 0L) {
            return ResponseEntity.badRequest().build();
        }

        var getPetByIdQuery = new GetPetByIdQuery(petId);
        var pet = petQueryService.handle(getPetByIdQuery);

        if (pet.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        var petEntity = pet.get();

        var profileImageUrl = profileImageStorageService.generatePresignedUrl(
                petEntity.getProfileImageKey()
        );

        var petResource = PetResourceFromEntityAssembler
                .toResourceFromEntity(petEntity, profileImageUrl);

        return new ResponseEntity<>(petResource, HttpStatus.CREATED);
    }

    /**
     * Retrieves a pet by its identifier.
     *
     * @param petId the pet identifier
     * @return the pet resource
     */
    @GetMapping("/{petId}")
    @Operation(
            summary = "Get pet by ID",
            description = "Retrieve a pet profile by its identifier"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pet found"),
            @ApiResponse(responseCode = "404", description = "Pet not found")
    })
    public ResponseEntity<PetResource> getPetById(
            @PathVariable Long petId) {

        var getPetByIdQuery = new GetPetByIdQuery(petId);
        var pet = petQueryService.handle(getPetByIdQuery);

        if (pet.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        var petEntity = pet.get();

        var profileImageUrl = profileImageStorageService.generatePresignedUrl(
                petEntity.getProfileImageKey()
        );

        var petResource = PetResourceFromEntityAssembler
                .toResourceFromEntity(petEntity, profileImageUrl);

        return ResponseEntity.ok(petResource);
    }


    /**
     * Updates a pet's profile information.
     *
     * @param petId the pet identifier
     * @param resource the update pet resource
     * @return the updated pet resource
     */
    @PutMapping("/{petId}")
    @Operation(
            summary = "Update a pet",
            description = "Update a pet's profile information"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pet updated"),
            @ApiResponse(responseCode = "400", description = "Invalid input"),
            @ApiResponse(responseCode = "404", description = "Pet not found")
    })
    public ResponseEntity<PetResource> updatePet(
            @PathVariable Long petId,
            @RequestBody UpdatePetResource resource) {

        var updatePetCommand = UpdatePetCommandFromResourceAssembler.toCommandFromResource(petId, resource);

        var updatedPet = petCommandService.handle(updatePetCommand);

        if (updatedPet.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        var petEntity = updatedPet.get();

        var profileImageUrl = profileImageStorageService.generatePresignedUrl(
                petEntity.getProfileImageKey()
        );

        var petResource = PetResourceFromEntityAssembler
                .toResourceFromEntity(petEntity, profileImageUrl);

        return ResponseEntity.ok(petResource);
    }

    /**
     * Updates a pet's profile image.
     *
     * @param petId the pet identifier
     * @param image the new profile image
     * @return the updated pet resource
     */
    @PutMapping(
            value = "/{petId}/image",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @Operation(
            summary = "Update pet image",
            description = "Replace a pet's profile image"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Image updated"),
            @ApiResponse(responseCode = "400", description = "Invalid image"),
            @ApiResponse(responseCode = "404", description = "Pet not found")
    })
    public ResponseEntity<PetResource> updatePetImage(
            @PathVariable Long petId,
            @RequestPart("image") MultipartFile image) {

        var getPetByIdQuery = new GetPetByIdQuery(petId);
        var pet = petQueryService.handle(getPetByIdQuery);

        if (pet.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        var previousImageKey = pet.get().getProfileImageKey();

        if (image == null || image.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        var newImageKey = profileImageStorageService.upload(image, IMAGE_FOLDER);

        if (newImageKey == null) {
            return ResponseEntity.badRequest().build();
        }

        Optional<Pet> updatedPet;

        try {
            var command = new UpdatePetImageCommand(petId, newImageKey);

            updatedPet = petCommandService.handle(command);

            if (updatedPet.isEmpty()) {
                throw new PetNotFoundException(petId);
            }

        } catch (RuntimeException e) {
            try {
                profileImageStorageService.delete(newImageKey);
            } catch (RuntimeException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }

        if (previousImageKey != null && !previousImageKey.equals(newImageKey)) {
            profileImageStorageService.delete(previousImageKey);
        }

        var petEntity = updatedPet.get();

        var profileImageUrl = profileImageStorageService.generatePresignedUrl(
                petEntity.getProfileImageKey()
        );

        var petResource = PetResourceFromEntityAssembler
                .toResourceFromEntity(petEntity, profileImageUrl);

        return ResponseEntity.ok(petResource);
    }

    /**
     * Archives a pet of the authenticated owner (for example, when it died or was given away).
     * The history is kept and the pet no longer counts for the plan limit.
     *
     * @param petId the pet identifier
     * @return the archived pet resource
     */
    @PutMapping("/{petId}/archive")
    @Operation(
            summary = "Archive a pet",
            description = "The owner archives a pet: its history is kept and it frees a place in the plan"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pet archived"),
            @ApiResponse(responseCode = "403", description = "Not the owner of the pet"),
            @ApiResponse(responseCode = "404", description = "Pet not found"),
            @ApiResponse(responseCode = "409", description = "The pet is already archived")
    })
    public ResponseEntity<PetResource> archivePet(@PathVariable Long petId) {

        return petCommandService.handle(new ArchivePetCommand(petId))
                .map(this::toResource)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Restores an archived pet of the authenticated owner, if the plan allows one more pet.
     *
     * @param petId the pet identifier
     * @return the restored pet resource
     */
    @PutMapping("/{petId}/restore")
    @Operation(
            summary = "Restore an archived pet",
            description = "The pet counts again for the plan: it needs an active subscription with room for one more pet"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pet restored"),
            @ApiResponse(responseCode = "403", description = "Not the owner, or no active subscription"),
            @ApiResponse(responseCode = "404", description = "Pet not found"),
            @ApiResponse(responseCode = "409", description = "The pet is not archived, or the plan limit was reached")
    })
    public ResponseEntity<PetResource> restorePet(@PathVariable Long petId) {

        return petCommandService.handle(new RestorePetCommand(petId))
                .map(this::toResource)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private PetResource toResource(Pet pet) {
        var profileImageUrl = profileImageStorageService.generatePresignedUrl(
                pet.getProfileImageKey());
        return PetResourceFromEntityAssembler.toResourceFromEntity(pet, profileImageUrl);
    }

    /**
     * Retrieves a pet by its unique identification code.
     *
     * @param petCode the pet identification code
     * @return the pet search resource
     */
    @GetMapping(params = "petCode")
    @Operation(
            summary = "Find pet by code",
            description = "Retrieve basic pet information using its unique identification code"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pet found"),
            @ApiResponse(responseCode = "400", description = "Invalid pet code"),
            @ApiResponse(responseCode = "403", description = "Access denied"),
            @ApiResponse(responseCode = "404", description = "Pet not found")
    })
    public ResponseEntity<PetSearchResource> getPetByCode(
            @RequestParam String petCode) {

        var query = new GetPetByCodeQuery(petCode);

        var pet = petQueryService.handle(query);

        if (pet.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        var petResource = PetSearchResourceFromEntityAssembler
                .toResourceFromEntity(pet.get());

        return ResponseEntity.ok(petResource);
    }
}
