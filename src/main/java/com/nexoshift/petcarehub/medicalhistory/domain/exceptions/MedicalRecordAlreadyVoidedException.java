package com.nexoshift.petcarehub.medicalhistory.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.ConflictException;

/** The allergy or vaccination was already voided (HTTP 409). */
public class MedicalRecordAlreadyVoidedException extends ConflictException {

  public MedicalRecordAlreadyVoidedException(Long recordId) {
    super("The record " + recordId + " was already voided");
  }
}
