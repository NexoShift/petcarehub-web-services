package com.nexoshift.petcarehub.clinicalattention.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.ConflictException;

/** The treatment is no longer ACTIVE, so its status cannot change again (409). */
public class InvalidTreatmentStateException extends ConflictException {

  public InvalidTreatmentStateException(String message) {
    super(message);
  }
}
