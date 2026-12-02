package com.nexoshift.petcarehub.profiles.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.NotFoundException;

/** The pet is not an active patient of the clinic (HTTP 404). */
public class ClinicPatientNotFoundException extends NotFoundException {

    public ClinicPatientNotFoundException(Long clinicId, Long petId) {
        super("Pet " + petId + " is not a patient of clinic " + clinicId);
    }
}
