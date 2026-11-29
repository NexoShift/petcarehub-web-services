package com.nexoshift.petcarehub.profiles.domain.model.commands;

/** The owner archives a pet: it stops counting for the plan limit and keeps its history. */
public record ArchivePetCommand(Long petId) {

    public ArchivePetCommand {
        if (petId == null || petId <= 0) {
            throw new IllegalArgumentException("Pet id must be greater than zero");
        }
    }
}
