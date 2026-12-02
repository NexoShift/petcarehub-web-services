package com.nexoshift.petcarehub.medicalhistory.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.NotFoundException;

/** The allergy or vaccination does not exist in the history of that pet (HTTP 404). */
public class MedicalRecordNotFoundException extends NotFoundException {

  public MedicalRecordNotFoundException(String type, Long petId, Long recordId) {
    super("The pet " + petId + " has no " + type + " with id " + recordId);
  }
}
