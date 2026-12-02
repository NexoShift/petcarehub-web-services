package com.nexoshift.petcarehub.medicalhistory.domain;

import com.nexoshift.petcarehub.medicalhistory.domain.exceptions.MedicalRecordAlreadyVoidedException;
import com.nexoshift.petcarehub.medicalhistory.domain.exceptions.MedicalRecordNotFoundException;
import com.nexoshift.petcarehub.medicalhistory.domain.model.aggregates.MedicalHistory;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordAllergyCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordConsultationCompletedCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordVaccinationCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.VoidAllergyCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.AllergySeverity;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.ReporterType;
import org.junit.jupiter.api.DisplayName;
import com.nexoshift.petcarehub.shared.domain.model.entities.AuditableModel;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MedicalHistoryTest {

  private static RecordConsultationCompletedCommand completed(long consultationId, Instant at) {
    return new RecordConsultationCompletedCommand(consultationId, 5L, 3L, 100L, "Otitis", at);
  }

  private static RecordVaccinationCommand vaccine(LocalDate appliedOn, LocalDate next) {
    return new RecordVaccinationCommand(5L, 10L, "Rabies", 1, appliedOn, next, null, null);
  }

  @Test
  @DisplayName("A repeated consultation event does not duplicate the entry")
  void idempotentEntries() {
    var history = new MedicalHistory(5L);
    var now = Instant.now();

    history.recordConsultationCompleted(completed(1L, now));
    history.recordConsultationCompleted(completed(1L, now));

    assertThat(history.getEntries()).hasSize(1);
  }

  @Test
  @DisplayName("The timeline comes most recent first")
  void timelineOrder() {
    var history = new MedicalHistory(5L);
    var now = Instant.now();

    history.recordConsultationCompleted(completed(1L, now.minus(10, ChronoUnit.DAYS)));
    history.recordConsultationCompleted(completed(2L, now));

    assertThat(history.getEntries()).extracting(entry -> entry.getReferenceId())
        .containsExactly(2L, 1L);
  }

  @Test
  @DisplayName("An allergy keeps who reported it; texts are trimmed")
  void allergy() {
    var history = new MedicalHistory(5L);

    var allergy = history.recordAllergy(new RecordAllergyCommand(5L, 10L, "  Chicken ", " ",
        AllergySeverity.MILD, null), ReporterType.OWNER);

    assertThat(allergy.getAllergen()).isEqualTo("Chicken");
    assertThat(allergy.getReaction()).isNull();
    assertThat(allergy.getReportedBy()).isEqualTo(ReporterType.OWNER);
  }

  @Test
  @DisplayName("A vaccination cannot be in the future and the booster must come after it")
  void vaccinationDates() {
    var history = new MedicalHistory(5L);
    var today = LocalDate.now();

    assertThatThrownBy(() -> history.recordVaccination(vaccine(today.plusDays(1), null), 100L, 3L))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> history.recordVaccination(vaccine(today, today), 100L, 3L))
        .isInstanceOf(IllegalArgumentException.class);
    history.recordVaccination(vaccine(today, today.plusYears(1)), 100L, 3L);
    assertThat(history.getVaccinations()).hasSize(1);
  }

  @Test
  @DisplayName("Allergen and severity are required")
  void allergyRequired() {
    assertThatThrownBy(() -> new RecordAllergyCommand(5L, 10L, " ", null, AllergySeverity.MILD,
        null)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new RecordAllergyCommand(5L, 10L, "Chicken", null, null, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  // ------------------------------------------------ upcoming vaccinations (2.2.0)

  private static RecordVaccinationCommand vaccine(String name, LocalDate appliedOn,
                                                  LocalDate next) {
    return new RecordVaccinationCommand(5L, 10L, name, 1, appliedOn, next, null, null);
  }

  @Test
  @DisplayName("Upcoming: boosters in the window and overdue ones, soonest first")
  void upcomingInWindow() {
    var history = new MedicalHistory(5L);
    var today = LocalDate.of(2026, 12, 2);
    history.recordVaccination(vaccine("Rabies", today.minusYears(1), today.plusDays(10)), 100L, 3L);
    history.recordVaccination(vaccine("Parvovirus", today.minusYears(1), today.minusDays(5)),
        100L, 3L);
    history.recordVaccination(vaccine("Leptospirosis", today.minusMonths(1), today.plusDays(90)),
        100L, 3L);
    history.recordVaccination(vaccine("Distemper", today.minusMonths(1), null), 100L, 3L);

    var upcoming = history.upcomingVaccinations(today, 30, clinic -> true);

    assertThat(upcoming).extracting(item -> item.vaccination().getVaccineName())
        .containsExactly("Parvovirus", "Rabies");
    assertThat(upcoming.get(0).isOverdue(today)).isTrue();
    assertThat(upcoming.get(0).daysUntilDue(today)).isEqualTo(-5);
    assertThat(upcoming.get(1).daysUntilDue(today)).isEqualTo(10);
    assertThat(upcoming.get(1).petId()).isEqualTo(5L);
    assertThat(history.upcomingVaccinations(today, 120, clinic -> true)).hasSize(3);
  }

  @Test
  @DisplayName("Upcoming: only the latest dose of each vaccine counts (name ignoring case)")
  void upcomingLatestDose() {
    var history = new MedicalHistory(5L);
    var today = LocalDate.of(2026, 12, 2);
    history.recordVaccination(vaccine("Rabies", today.minusYears(1), today.minusDays(3)), 100L, 3L);
    history.recordVaccination(vaccine(" rabies ", today.minusDays(2), today.plusYears(1)), 100L,
        3L);

    assertThat(history.upcomingVaccinations(today, 30, clinic -> true)).isEmpty();
  }

  @Test
  @DisplayName("Upcoming: a booster applied in a clinic the requester cannot see hides the old one")
  void upcomingOtherClinic() {
    var history = new MedicalHistory(5L);
    var today = LocalDate.of(2026, 12, 2);
    history.recordVaccination(vaccine("Rabies", today.minusYears(1), today.plusDays(5)), 100L, 3L);
    history.recordVaccination(vaccine("Rabies", today.minusDays(1), today.plusDays(20)), 200L, 4L);

    assertThat(history.upcomingVaccinations(today, 30, Long.valueOf(3L)::equals)).isEmpty();
    assertThat(history.upcomingVaccinations(today, 30, Long.valueOf(4L)::equals))
        .extracting(item -> item.vaccination().getClinicId()).containsExactly(4L);
  }

  // ------------------------------------------------ void records (2.2.0)

  private static <T extends AuditableModel> T withId(T record, long id) {
    ReflectionTestUtils.setField(record, "id", id);
    return record;
  }

  private static MedicalHistory historyWithRecords() {
    var history = new MedicalHistory(5L);
    withId(history.recordAllergy(new RecordAllergyCommand(5L, 20L, "Penicillin", null,
        AllergySeverity.SEVERE, null), ReporterType.OWNER), 1L);
    withId(history.recordVaccination(vaccine("Rabies", LocalDate.now().minusYears(1),
        LocalDate.now().plusDays(5)), 100L, 3L), 2L);
    return history;
  }

  @Test
  @DisplayName("A voided allergy keeps who, when and why, and leaves the visible history")
  void voidAllergy() {
    var history = historyWithRecords();

    var allergy = history.voidAllergy(1L, "  Wrong pet ", 20L);

    assertThat(allergy.isVoided()).isTrue();
    assertThat(allergy.getVoidReason()).isEqualTo("Wrong pet");
    assertThat(allergy.getVoidedByUserId()).isEqualTo(20L);
    assertThat(allergy.getVoidedAt()).isNotNull();
    assertThat(history.visibleTo(clinic -> true).allergies()).isEmpty();
    assertThat(history.visibleTo(clinic -> true, true).allergies()).hasSize(1);
    assertThat(history.getActiveAllergies()).isEmpty();
  }

  @Test
  @DisplayName("A voided vaccination leaves the history and the reminders")
  void voidVaccination() {
    var history = historyWithRecords();

    history.voidVaccination(2L, "Typo in the date", 10L);

    assertThat(history.visibleTo(clinic -> true).vaccinations()).isEmpty();
    assertThat(history.visibleTo(clinic -> true, true).vaccinations()).hasSize(1);
    assertThat(history.upcomingVaccinations(LocalDate.now(), 30, clinic -> true)).isEmpty();
  }

  @Test
  @DisplayName("Voiding twice is 409, an unknown record is 404 and the reason is required")
  void voidRules() {
    var history = historyWithRecords();
    history.voidAllergy(1L, "Mistake", 20L);

    assertThatThrownBy(() -> history.voidAllergy(1L, "Again", 20L))
        .isInstanceOf(MedicalRecordAlreadyVoidedException.class);
    assertThatThrownBy(() -> history.voidAllergy(9L, "Mistake", 20L))
        .isInstanceOf(MedicalRecordNotFoundException.class);
    assertThatThrownBy(() -> history.voidVaccination(9L, "Mistake", 20L))
        .isInstanceOf(MedicalRecordNotFoundException.class);
    assertThatThrownBy(() -> history.voidVaccination(2L, " ", 20L))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new VoidAllergyCommand(5L, 1L, 20L, " "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new VoidAllergyCommand(5L, 1L, 20L, "x".repeat(501)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
