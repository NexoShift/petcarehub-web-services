package com.nexoshift.petcarehub.profiles.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.ConflictException;

/** The operation needs an active pet, but the pet is archived (HTTP 409). */
public class PetArchivedException extends ConflictException {

    public PetArchivedException(Long petId) {
        super("Pet " + petId + " is archived. Restore it first");
    }
}
