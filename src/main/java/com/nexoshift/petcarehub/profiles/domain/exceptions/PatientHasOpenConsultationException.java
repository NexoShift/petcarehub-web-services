package com.nexoshift.petcarehub.profiles.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.ConflictException;

/** A patient cannot be discharged while it has an open consultation in the clinic (HTTP 409). */
public class PatientHasOpenConsultationException extends ConflictException {

    public PatientHasOpenConsultationException(Long clinicId, Long petId) {
        super("Pet " + petId + " has an open consultation in clinic " + clinicId
                + ". Complete or cancel it first");
    }
}
