package com.nexoshift.petcarehub.profiles.domain.model.aggregates;

import com.nexoshift.petcarehub.profiles.domain.exceptions.ClinicPatientDischargedException;
import com.nexoshift.petcarehub.profiles.domain.model.commands.CreateClinicPatientCommand;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.ClinicId;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.PetId;
import com.nexoshift.petcarehub.shared.domain.model.aggregates.AuditableAbstractAggregateRoot;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import lombok.Getter;

import java.time.Instant;

/**
 * Aggregate root representing a pet registered as a patient of a clinic.
 *
 * <p>The clinic can discharge the patient (for example the owner moved to another city). The
 * link is not deleted: it keeps when and why, and the clinic loses access to the pet. If the
 * owner comes back and shares the pet code again, the same link is readmitted.
 */
@Getter
@Entity
public class ClinicPatient
        extends AuditableAbstractAggregateRoot<ClinicPatient> {

    @Embedded
    @AttributeOverride(name = "clinicId", column = @Column(name = "clinic_id", nullable = false))
    private ClinicId clinicId;

    @Embedded
    @AttributeOverride(name = "petId", column = @Column(name = "pet_id", nullable = false))
    private PetId petId;

    @Column(nullable = false, updatable = false)
    private Instant registeredAt;

    /** Null while the pet is an active patient. */
    private Instant dischargedAt;

    @Column(length = DISCHARGE_REASON_MAX_LENGTH)
    private String dischargeReason;

    public static final int DISCHARGE_REASON_MAX_LENGTH = 500;

    protected ClinicPatient() {
        super();
    }

    /**
     * Creates a clinic patient from a command.
     *
     * @param command the create clinic patient command
     */
    public ClinicPatient(CreateClinicPatientCommand command) {
        this();

        this.clinicId = new ClinicId(command.clinicId());
        this.petId = new PetId(command.petId());
        this.registeredAt = Instant.now();
    }

    public boolean isActive() {
        return dischargedAt == null;
    }

    /** Ends the relationship with the clinic. The reason is optional. */
    public void discharge(String reason) {
        if (!isActive()) {
            throw new ClinicPatientDischargedException(clinicId.clinicId(), petId.petId());
        }
        if (reason != null && reason.trim().length() > DISCHARGE_REASON_MAX_LENGTH) {
            throw new IllegalArgumentException("Discharge reason must have at most "
                    + DISCHARGE_REASON_MAX_LENGTH + " characters");
        }
        this.dischargedAt = Instant.now();
        this.dischargeReason = reason == null || reason.isBlank() ? null : reason.trim();
    }

    /** The owner shared the pet code again: the pet is a patient of the clinic once more. */
    public void readmit() {
        this.dischargedAt = null;
        this.dischargeReason = null;
    }
}
