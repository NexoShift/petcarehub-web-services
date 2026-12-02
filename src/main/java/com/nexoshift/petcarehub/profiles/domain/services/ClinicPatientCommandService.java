package com.nexoshift.petcarehub.profiles.domain.services;

import com.nexoshift.petcarehub.profiles.domain.model.aggregates.ClinicPatient;
import com.nexoshift.petcarehub.profiles.domain.model.commands.CreateClinicPatientCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.DischargeClinicPatientCommand;

/**
 * Service for handling clinic patient commands.
 */
public interface ClinicPatientCommandService {

    Long handle(CreateClinicPatientCommand command);

    /** Only a clinic admin of the clinic. 404 if not an active patient, 409 with an open consultation. */
    ClinicPatient handle(DischargeClinicPatientCommand command);
}
