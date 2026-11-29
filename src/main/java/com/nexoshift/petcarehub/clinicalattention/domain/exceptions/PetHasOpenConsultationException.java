package com.nexoshift.petcarehub.clinicalattention.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.ConflictException;

/**
 * The pet already has a consultation that is CREATED or IN_PROGRESS (HTTP 409). It must be
 * completed or cancelled before a new one is opened, so the clinical record stays in order.
 */
public class PetHasOpenConsultationException extends ConflictException {

  public PetHasOpenConsultationException(Long petId) {
    super("Pet " + petId + " already has an open clinical consultation."
        + " Complete or cancel it before opening a new one");
  }
}
