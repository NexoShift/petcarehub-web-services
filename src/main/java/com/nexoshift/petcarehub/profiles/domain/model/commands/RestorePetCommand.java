package com.nexoshift.petcarehub.profiles.domain.model.commands;

/** The owner restores an archived pet. The plan must allow one more active pet. */
public record RestorePetCommand(Long petId) {

    public RestorePetCommand {
        if (petId == null || petId <= 0) {
            throw new IllegalArgumentException("Pet id must be greater than zero");
        }
    }
}
