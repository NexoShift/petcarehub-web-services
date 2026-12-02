package com.nexoshift.petcarehub.profiles.application.internal.commandservices;

import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.ClinicalAttentionExternalService;
import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.IamExternalService;
import com.nexoshift.petcarehub.profiles.domain.exceptions.ClinicNotFoundException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.ClinicPatientAlreadyExistsException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.ClinicPatientNotFoundException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.PatientHasOpenConsultationException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.PetArchivedException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.PetNotFoundException;
import com.nexoshift.petcarehub.profiles.domain.exceptions.ProfileOperationNotAllowedException;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.ClinicPatient;
import com.nexoshift.petcarehub.profiles.domain.model.commands.CreateClinicPatientCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.DischargeClinicPatientCommand;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.ClinicId;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.PetId;
import com.nexoshift.petcarehub.profiles.domain.services.ClinicPatientCommandService;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.ClinicPatientRepository;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.ClinicRepository;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.PetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementation of the clinic patient command service.
 *
 * @see ClinicPatientCommandService
 * @see ClinicPatientRepository
 */
@Service
public class ClinicPatientCommandServiceImpl implements ClinicPatientCommandService {

    private final ClinicPatientRepository clinicPatientRepository;
    private final ClinicRepository clinicRepository;
    private final PetRepository petRepository;
    private final IamExternalService iamExternalService;
    private final ClinicalAttentionExternalService clinicalAttentionExternalService;

    /**
     * Constructs the clinic patient command service.
     *
     * @param clinicPatientRepository the clinic patient repository
     * @param clinicRepository the clinic repository
     * @param petRepository the pet repository
     */
    public ClinicPatientCommandServiceImpl(
            ClinicPatientRepository clinicPatientRepository,
            ClinicRepository clinicRepository,
            PetRepository petRepository,
            IamExternalService iamExternalService,
            ClinicalAttentionExternalService clinicalAttentionExternalService) {

        this.clinicPatientRepository = clinicPatientRepository;
        this.clinicRepository = clinicRepository;
        this.petRepository = petRepository;
        this.iamExternalService = iamExternalService;
        this.clinicalAttentionExternalService = clinicalAttentionExternalService;
    }

    /**
     * Registers a pet as a patient of a clinic.
     * The clinic must send the pet code shared by the owner (consent).
     *
     * @param command the create clinic patient command
     * @return the created clinic patient identifier
     */
    @Override
    @Transactional
    public Long handle(CreateClinicPatientCommand command) {

        var clinic = clinicRepository.findById(command.clinicId())
                .orElseThrow(() -> new ClinicNotFoundException(command.clinicId()));

        var authenticatedUserId = iamExternalService.fetchAuthenticatedUserId();

        var isClinicAdmin = iamExternalService.userHasRole(
                authenticatedUserId, "ROLE_CLINIC_ADMIN");

        var isVeterinarian = iamExternalService.userHasRole(
                authenticatedUserId, "ROLE_VETERINARIAN");

        var accountId = iamExternalService.fetchAccountIdByUserId(
                authenticatedUserId);

        if ((!isClinicAdmin && !isVeterinarian)
                || !clinic.getAccountId().accountId().equals(accountId)) {
            throw new ProfileOperationNotAllowedException("You are not authorized to register patients in this clinic");
        }

        var pet = petRepository.findById(command.petId())
                .orElseThrow(() -> new PetNotFoundException(command.petId()));

        // The pet code is the owner's consent: without it a clinic could register any pet
        // id and read its history. The same message for every mismatch reveals nothing.
        if (!pet.getPetCode().value().equalsIgnoreCase(command.petCode().trim())) {
            throw new ProfileOperationNotAllowedException(
                    "The pet code does not match: ask the owner for the pet's code");
        }

        if (pet.isArchived()) {
            throw new PetArchivedException(command.petId());
        }

        var clinicId = new ClinicId(command.clinicId());
        var petId = new PetId(command.petId());

        var existing = clinicPatientRepository
                .findFirstByClinicIdAndPetIdOrderByIdDesc(clinicId, petId);

        if (existing.isPresent() && existing.get().isActive()) {
            throw new ClinicPatientAlreadyExistsException(
                    command.clinicId(), command.petId());
        }

        // A discharged patient that comes back (the owner shared the code again) is readmitted:
        // the same link, so its history with the clinic stays in one place.
        if (existing.isPresent()) {
            existing.get().readmit();
            return clinicPatientRepository.save(existing.get()).getId();
        }

        var clinicPatient = new ClinicPatient(command);

        return clinicPatientRepository.save(clinicPatient).getId();
    }

    /**
     * Discharges a patient: the clinic stops seeing the pet. Only the clinic admin decides it.
     *
     * @param command the discharge command
     * @return the discharged link, with when and why
     */
    @Override
    @Transactional
    public ClinicPatient handle(DischargeClinicPatientCommand command) {

        var clinic = clinicRepository.findById(command.clinicId())
                .orElseThrow(() -> new ClinicNotFoundException(command.clinicId()));

        var authenticatedUserId = iamExternalService.fetchAuthenticatedUserId();

        var isClinicAdmin = iamExternalService.userHasRole(
                authenticatedUserId, "ROLE_CLINIC_ADMIN");

        var accountId = iamExternalService.fetchAccountIdByUserId(
                authenticatedUserId);

        if (!isClinicAdmin || !clinic.getAccountId().accountId().equals(accountId)) {
            throw new ProfileOperationNotAllowedException(
                    "Only the administrator of the clinic can discharge patients");
        }

        var clinicPatient = clinicPatientRepository
                .findFirstByClinicIdAndPetIdOrderByIdDesc(
                        new ClinicId(command.clinicId()), new PetId(command.petId()))
                .filter(ClinicPatient::isActive)
                .orElseThrow(() -> new ClinicPatientNotFoundException(
                        command.clinicId(), command.petId()));

        if (clinicalAttentionExternalService.hasOpenConsultationInClinic(
                command.petId(), command.clinicId())) {
            throw new PatientHasOpenConsultationException(command.clinicId(), command.petId());
        }

        clinicPatient.discharge(command.reason());

        return clinicPatientRepository.save(clinicPatient);
    }
}
