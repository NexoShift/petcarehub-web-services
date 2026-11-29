package com.nexoshift.petcarehub.profiles.application.internal.seats;

import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.IamExternalService;
import com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl.SubscriptionsExternalService;
import com.nexoshift.petcarehub.profiles.domain.exceptions.ClinicNotFoundException;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.ClinicId;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.UserId;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.ClinicRepository;
import com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories.VeterinarianRepository;
import org.springframework.stereotype.Service;

/**
 * Seats of the clinic plan. A veterinarian takes a seat while their IAM user is active: when the
 * clinic holder deactivates a member, the seat is free for another veterinarian, and when the
 * holder activates the member again, the plan must still have a free seat.
 */
@Service
public class VeterinarianSeatService {

    private final VeterinarianRepository veterinarianRepository;
    private final ClinicRepository clinicRepository;
    private final IamExternalService iamExternalService;
    private final SubscriptionsExternalService subscriptionsExternalService;

    public VeterinarianSeatService(
            VeterinarianRepository veterinarianRepository,
            ClinicRepository clinicRepository,
            IamExternalService iamExternalService,
            SubscriptionsExternalService subscriptionsExternalService) {

        this.veterinarianRepository = veterinarianRepository;
        this.clinicRepository = clinicRepository;
        this.iamExternalService = iamExternalService;
        this.subscriptionsExternalService = subscriptionsExternalService;
    }

    /** Veterinarians of the clinic whose IAM user is active. */
    public long countOccupiedSeats(ClinicId clinicId) {

        return veterinarianRepository.findByClinicId(clinicId).stream()
                .filter(veterinarian -> iamExternalService.existsActiveUser(
                        veterinarian.getUserId().userId()))
                .count();
    }

    /**
     * Fails with 403 without an active subscription and with 409 when every seat of the plan is
     * taken. It locks the subscription first, so two requests cannot take the last seat together.
     */
    public void ensureSeatAvailable(Long clinicAccountId, ClinicId clinicId) {

        subscriptionsExternalService.lockActiveSubscription(clinicAccountId);
        subscriptionsExternalService.ensureVeterinarianRegistrationAllowed(
                clinicAccountId, countOccupiedSeats(clinicId));
    }

    /**
     * Called before an inactive member is activated again. Users without a veterinarian profile
     * take no seat, so nothing is checked for them.
     */
    public void ensureSeatForReactivation(Long userId) {

        var veterinarian = veterinarianRepository.findByUserId(new UserId(userId));
        if (veterinarian.isEmpty()) {
            return;
        }
        var clinicId = veterinarian.get().getClinicId();
        var clinic = clinicRepository.findById(clinicId.clinicId())
                .orElseThrow(() -> new ClinicNotFoundException(clinicId.clinicId()));
        ensureSeatAvailable(clinic.getAccountId().accountId(), clinicId);
    }
}
