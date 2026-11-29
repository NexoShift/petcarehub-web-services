package com.nexoshift.petcarehub.clinicalattention.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.ConflictException;

/** The owner archived the pet, so no new consultation can be opened for it (HTTP 409). */
public class PetArchivedException extends ConflictException {

  public PetArchivedException(Long petId) {
    super("Pet " + petId + " is archived by its owner: no new consultation can be opened");
  }
}
