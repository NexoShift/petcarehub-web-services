package com.nexoshift.petcarehub.clinicalattention.domain;

import com.nexoshift.petcarehub.clinicalattention.domain.exceptions.InvalidConsultationStateException;
import com.nexoshift.petcarehub.clinicalattention.domain.exceptions.InvalidTreatmentStateException;
import com.nexoshift.petcarehub.clinicalattention.domain.exceptions.TreatmentNotFoundException;
import com.nexoshift.petcarehub.clinicalattention.domain.model.aggregates.ClinicalConsultation;
import com.nexoshift.petcarehub.clinicalattention.domain.model.commands.ChangeTreatmentStatusCommand;
import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.VeterinarianId;
import com.nexoshift.petcarehub.clinicalattention.support.ClinicalTestSupport;
import com.nexoshift.petcarehub.clinicalattention.domain.model.commands.RegisterPrescriptionCommand;
import com.nexoshift.petcarehub.clinicalattention.domain.model.commands.RegisterPrescriptionCommand.MedicationItem;
import com.nexoshift.petcarehub.clinicalattention.domain.model.commands.RegisterTreatmentCommand;
import com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects.TreatmentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static com.nexoshift.petcarehub.clinicalattention.support.ClinicalFixtures.CONSULTATION_ID;
import static com.nexoshift.petcarehub.clinicalattention.support.ClinicalFixtures.USER_ID;
import static com.nexoshift.petcarehub.clinicalattention.support.ClinicalFixtures.inProgressConsultation;
import static com.nexoshift.petcarehub.clinicalattention.support.ClinicalFixtures.newConsultation;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TreatmentAndPrescriptionTest {

  private static final MedicationItem AMOXICILLIN =
      new MedicationItem(" Amoxicillin ", "250 mg", "Every 12 hours", "10 days", " ");

  private static RegisterTreatmentCommand treatment(LocalDate start, LocalDate end) {
    return new RegisterTreatmentCommand(CONSULTATION_ID, USER_ID, "Diet", "Rice", start, end);
  }

  @Test
  @DisplayName("A treatment starts ACTIVE and is signed by the vet in charge")
  void treatmentIsActive() {
    var consultation = inProgressConsultation();

    var treatment = consultation.registerTreatment(treatment(LocalDate.now(), null));

    assertThat(treatment.getTreatmentStatus()).isEqualTo(TreatmentStatus.ACTIVE);
    assertThat(treatment.getPrescribedBy()).isEqualTo(consultation.getVeterinarianId());
    assertThat(consultation.getTreatments()).hasSize(1);
  }

  @Test
  @DisplayName("A treatment cannot end before it starts")
  void treatmentDates() {
    var today = LocalDate.now();

    assertThatThrownBy(() -> treatment(today, today.minusDays(1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("A prescription keeps its medications trimmed and the issue date is set by the server")
  void prescriptionIsIssuedNow() {
    var consultation = inProgressConsultation();
    var before = Instant.now();

    var prescription = consultation.registerPrescription(
        new RegisterPrescriptionCommand(CONSULTATION_ID, USER_ID, null, List.of(AMOXICILLIN)));

    assertThat(prescription.getIssuedAt()).isBetween(before, Instant.now());
    assertThat(prescription.getMedications()).singleElement()
        .satisfies(medication -> {
          assertThat(medication.getName()).isEqualTo("Amoxicillin");
          assertThat(medication.getIndication()).isNull();
        });
  }

  @Test
  @DisplayName("A prescription needs at least one medication")
  void prescriptionNeedsMedication() {
    assertThatThrownBy(() -> new RegisterPrescriptionCommand(CONSULTATION_ID, USER_ID, "x",
        List.of())).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new RegisterPrescriptionCommand(CONSULTATION_ID, USER_ID, "x",
        null)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("A medication needs name, dosage, frequency and duration")
  void medicationRequiredFields() {
    assertThatThrownBy(() -> new MedicationItem("Amoxicillin", " ", "Every 12 hours", "10 days",
        null)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("Treatments and prescriptions are rejected before the consultation starts")
  void needsInProgress() {
    var consultation = newConsultation();

    assertThatThrownBy(() -> consultation.registerTreatment(treatment(LocalDate.now(), null)))
        .isInstanceOf(InvalidConsultationStateException.class);
    assertThatThrownBy(() -> consultation.registerPrescription(new RegisterPrescriptionCommand(
        CONSULTATION_ID, USER_ID, null, List.of(AMOXICILLIN))))
        .isInstanceOf(InvalidConsultationStateException.class);
  }

  // ------------------------------------------------ status of a treatment (2.2.0)

  private static final VeterinarianId FOLLOW_UP_VET = new VeterinarianId(77L);

  private static ChangeTreatmentStatusCommand change(Long treatmentId, TreatmentStatus status,
                                                     String reason) {
    return new ChangeTreatmentStatusCommand(CONSULTATION_ID, treatmentId, USER_ID, status, reason);
  }

  private static ClinicalConsultation withTreatment() {
    var consultation = inProgressConsultation();
    var treatment = consultation.registerTreatment(treatment(LocalDate.now(), null));
    ClinicalTestSupport.withId(treatment, 5L);
    return consultation;
  }

  @Test
  @DisplayName("Completing a treatment keeps who, when and the optional reason")
  void completesTreatment() {
    var consultation = withTreatment();
    var before = Instant.now();

    var treatment = consultation.changeTreatmentStatus(
        change(5L, TreatmentStatus.COMPLETED, "  Healed "), FOLLOW_UP_VET);

    assertThat(treatment.getTreatmentStatus()).isEqualTo(TreatmentStatus.COMPLETED);
    assertThat(treatment.getStatusReason()).isEqualTo("Healed");
    assertThat(treatment.getStatusChangedBy()).isEqualTo(FOLLOW_UP_VET);
    assertThat(treatment.getStatusChangedAt()).isBetween(before, Instant.now());
    assertThat(treatment.isActive()).isFalse();
  }

  @Test
  @DisplayName("A treatment can be completed without a reason")
  void completesWithoutReason() {
    var treatment = withTreatment().changeTreatmentStatus(
        change(5L, TreatmentStatus.COMPLETED, " "), FOLLOW_UP_VET);

    assertThat(treatment.getStatusReason()).isNull();
  }

  @Test
  @DisplayName("Suspending needs a reason")
  void suspendNeedsReason() {
    assertThatThrownBy(() -> change(5L, TreatmentStatus.SUSPENDED, " "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> change(5L, TreatmentStatus.ACTIVE, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> change(5L, TreatmentStatus.COMPLETED, "x".repeat(501)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @DisplayName("Only an ACTIVE treatment changes: COMPLETED and SUSPENDED are final")
  void statusIsFinal() {
    var consultation = withTreatment();
    var treatment = consultation.changeTreatmentStatus(
        change(5L, TreatmentStatus.SUSPENDED, "Allergic reaction"), FOLLOW_UP_VET);

    assertThat(treatment.getTreatmentStatus()).isEqualTo(TreatmentStatus.SUSPENDED);
    assertThatThrownBy(() -> consultation.changeTreatmentStatus(
        change(5L, TreatmentStatus.COMPLETED, null), FOLLOW_UP_VET))
        .isInstanceOf(InvalidTreatmentStateException.class);
  }

  @Test
  @DisplayName("An unknown treatment is 404")
  void unknownTreatment() {
    assertThatThrownBy(() -> withTreatment().changeTreatmentStatus(
        change(99L, TreatmentStatus.COMPLETED, null), FOLLOW_UP_VET))
        .isInstanceOf(TreatmentNotFoundException.class);
  }

  @Test
  @DisplayName("The treatments of a cancelled consultation cannot change")
  void cancelledConsultation() {
    var consultation = withTreatment();
    consultation.cancel("Owner left");

    assertThatThrownBy(() -> consultation.changeTreatmentStatus(
        change(5L, TreatmentStatus.COMPLETED, null), FOLLOW_UP_VET))
        .isInstanceOf(InvalidConsultationStateException.class);
  }
}
