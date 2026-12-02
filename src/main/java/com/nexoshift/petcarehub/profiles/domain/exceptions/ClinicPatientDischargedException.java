package com.nexoshift.petcarehub.profiles.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.ConflictException;

/** The pet was already discharged from the clinic (HTTP 409). */
public class ClinicPatientDischargedException extends ConflictException {

    public ClinicPatientDischargedException(Long clinicId, Long petId) {
        super("Pet " + petId + " was already discharged from clinic " + clinicId);
    }
}
