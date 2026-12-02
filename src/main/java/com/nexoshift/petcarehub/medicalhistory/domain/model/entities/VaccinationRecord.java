package com.nexoshift.petcarehub.medicalhistory.domain.model.entities;

import com.nexoshift.petcarehub.medicalhistory.domain.exceptions.MedicalRecordAlreadyVoidedException;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.MedicalHistoryFieldLimits;
import com.nexoshift.petcarehub.shared.domain.model.entities.AuditableModel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Vaccine applied to the pet (RegistroVacunacion), certified by a veterinarian of a clinic.
 * {@code nextDoseOn} is the date of the booster, if any.
 */
@Entity
public class VaccinationRecord extends AuditableModel {

  @Column(nullable = false, length = MedicalHistoryFieldLimits.VACCINE_NAME)
  private String vaccineName;

  private Integer doseNumber;

  @Column(nullable = false)
  private LocalDate appliedOn;

  private LocalDate nextDoseOn;

  @Column(length = MedicalHistoryFieldLimits.BATCH_NUMBER)
  private String batchNumber;

  @Column(length = MedicalHistoryFieldLimits.NOTES)
  private String notes;

  @Column(nullable = false)
  private Long veterinarianId;

  @Column(nullable = false)
  private Long clinicId;

  // A record entered by mistake is VOIDED, never deleted: it keeps who, when and why.

  private Instant voidedAt;

  @Column(length = MedicalHistoryFieldLimits.VOID_REASON)
  private String voidReason;

  private Long voidedByUserId;

  protected VaccinationRecord() {
  }

  public VaccinationRecord(String vaccineName, Integer doseNumber, LocalDate appliedOn,
      LocalDate nextDoseOn, String batchNumber, String notes, Long veterinarianId,
      Long clinicId) {
    if (vaccineName == null || vaccineName.isBlank()) {
      throw new IllegalArgumentException("Vaccine name is required");
    }
    if (appliedOn == null) {
      throw new IllegalArgumentException("Application date is required");
    }
    if (appliedOn.isAfter(LocalDate.now())) {
      throw new IllegalArgumentException("Application date cannot be in the future");
    }
    if (nextDoseOn != null && !nextDoseOn.isAfter(appliedOn)) {
      throw new IllegalArgumentException("Next dose date must be after the application date");
    }
    if (doseNumber != null
        && (doseNumber < 1 || doseNumber > MedicalHistoryFieldLimits.MAX_DOSE_NUMBER)) {
      throw new IllegalArgumentException("Dose number must be between 1 and "
          + MedicalHistoryFieldLimits.MAX_DOSE_NUMBER);
    }
    if (veterinarianId == null || clinicId == null) {
      throw new IllegalArgumentException("Veterinarian and clinic are required");
    }
    this.vaccineName = vaccineName;
    this.doseNumber = doseNumber;
    this.appliedOn = appliedOn;
    this.nextDoseOn = nextDoseOn;
    this.batchNumber = batchNumber;
    this.notes = notes;
    this.veterinarianId = veterinarianId;
    this.clinicId = clinicId;
  }

  public String getVaccineName() {
    return vaccineName;
  }

  public Integer getDoseNumber() {
    return doseNumber;
  }

  public LocalDate getAppliedOn() {
    return appliedOn;
  }

  public LocalDate getNextDoseOn() {
    return nextDoseOn;
  }

  public String getBatchNumber() {
    return batchNumber;
  }

  public String getNotes() {
    return notes;
  }

  public Long getVeterinarianId() {
    return veterinarianId;
  }

  public Long getClinicId() {
    return clinicId;
  }

  /** Marks the record as entered by mistake. It stays stored for audit. */
  public void voidRecord(String reason, Long userId) {
    if (isVoided()) {
      throw new MedicalRecordAlreadyVoidedException(getId());
    }
    if (reason == null || reason.isBlank()) {
      throw new IllegalArgumentException("The reason is required to void a record");
    }
    if (reason.trim().length() > MedicalHistoryFieldLimits.VOID_REASON) {
      throw new IllegalArgumentException("The reason must not exceed "
          + MedicalHistoryFieldLimits.VOID_REASON + " characters");
    }
    if (userId == null) {
      throw new IllegalArgumentException("User is required");
    }
    this.voidedAt = Instant.now();
    this.voidReason = reason.trim();
    this.voidedByUserId = userId;
  }

  public boolean isVoided() {
    return voidedAt != null;
  }

  public Instant getVoidedAt() {
    return voidedAt;
  }

  public String getVoidReason() {
    return voidReason;
  }

  public Long getVoidedByUserId() {
    return voidedByUserId;
  }
}
