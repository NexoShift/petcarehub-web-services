package com.nexoshift.petcarehub.clinicalattention.domain.model.entities;

import com.nexoshift.petcarehub.clinicalattention.domain.exceptions.InvalidTreatmentStateException;
import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.ClinicalFieldLimits;
import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.TreatmentStatus;
import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.VeterinarianId;
import com.nexoshift.petcarehub.shared.domain.model.entities.AuditableModel;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Therapeutic plan indicated by the veterinarian during the consultation (for example a diet,
 * cures or physiotherapy). Like every clinical record it is never overwritten (CON-01).
 * {@code endDate} is optional for treatments without a known end.
 *
 * <p>It starts ACTIVE. Later a veterinarian of the clinic can mark it COMPLETED (the pet
 * finished it) or SUSPENDED (stopped early, with a reason). Both are final: the record keeps
 * when and why its status changed.
 */
@Entity
public class Treatment extends AuditableModel {

  @Column(nullable = false, length = ClinicalFieldLimits.TREATMENT_DESCRIPTION)
  private String description;

  @Column(nullable = false, length = ClinicalFieldLimits.TREATMENT_INSTRUCTION)
  private String instruction;

  @Column(nullable = false)
  private LocalDate startDate;

  private LocalDate endDate;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private TreatmentStatus treatmentStatus;

  @Embedded
  @AttributeOverride(name = "veterinarianId",
          column = @Column(name = "prescribed_by_veterinarian_id", nullable = false))
  private VeterinarianId prescribedBy;

  @Column(length = ClinicalFieldLimits.TREATMENT_STATUS_REASON)
  private String statusReason;

  private Instant statusChangedAt;

  @Embedded
  @AttributeOverride(name = "veterinarianId",
          column = @Column(name = "status_changed_by_veterinarian_id"))
  private VeterinarianId statusChangedBy;

  protected Treatment() {
  }

  public Treatment(String description, String instruction, LocalDate startDate,
                   LocalDate endDate, VeterinarianId prescribedBy) {
    if (description == null || description.isBlank()) {
      throw new IllegalArgumentException("Treatment description is required");
    }
    if (instruction == null || instruction.isBlank()) {
      throw new IllegalArgumentException("Treatment instruction is required");
    }
    if (startDate == null) {
      throw new IllegalArgumentException("Treatment start date is required");
    }
    if (endDate != null && endDate.isBefore(startDate)) {
      throw new IllegalArgumentException("Treatment end date cannot be before the start date");
    }
    if (prescribedBy == null) {
      throw new IllegalArgumentException("Veterinarian is required");
    }
    this.description = description;
    this.instruction = instruction;
    this.startDate = startDate;
    this.endDate = endDate;
    this.treatmentStatus = TreatmentStatus.ACTIVE;
    this.prescribedBy = prescribedBy;
  }

  /** ACTIVE to COMPLETED. The reason is optional (for example "Healed"). */
  public void complete(String reason, VeterinarianId changedBy) {
    changeStatus(TreatmentStatus.COMPLETED, reason, changedBy);
  }

  /** ACTIVE to SUSPENDED. The reason is required: the next vet must know why it stopped. */
  public void suspend(String reason, VeterinarianId changedBy) {
    if (reason == null || reason.isBlank()) {
      throw new IllegalArgumentException("The reason is required to suspend a treatment");
    }
    changeStatus(TreatmentStatus.SUSPENDED, reason, changedBy);
  }

  private void changeStatus(TreatmentStatus newStatus, String reason, VeterinarianId changedBy) {
    if (treatmentStatus != TreatmentStatus.ACTIVE) {
      throw new InvalidTreatmentStateException(
              "Only an ACTIVE treatment can be " + newStatus + " (current status: "
                      + treatmentStatus + ")");
    }
    if (changedBy == null) {
      throw new IllegalArgumentException("Veterinarian is required");
    }
    this.treatmentStatus = newStatus;
    this.statusReason = reason == null || reason.isBlank() ? null : reason.trim();
    this.statusChangedAt = Instant.now();
    this.statusChangedBy = changedBy;
  }

  public boolean isActive() {
    return treatmentStatus == TreatmentStatus.ACTIVE;
  }

  public String getDescription() {
    return description;
  }

  public String getInstruction() {
    return instruction;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }

  public TreatmentStatus getTreatmentStatus() {
    return treatmentStatus;
  }

  public VeterinarianId getPrescribedBy() {
    return prescribedBy;
  }

  public String getStatusReason() {
    return statusReason;
  }

  public Instant getStatusChangedAt() {
    return statusChangedAt;
  }

  public VeterinarianId getStatusChangedBy() {
    return statusChangedBy;
  }
}
