package com.nexoshift.petcarehub.medicalhistory.domain.model.aggregates;

import com.nexoshift.petcarehub.medicalhistory.domain.exceptions.MedicalRecordNotFoundException;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordAllergyCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordConsultationCompletedCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordExamResultValidatedCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordVaccinationCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.entities.Allergy;
import com.nexoshift.petcarehub.medicalhistory.domain.model.entities.MedicalHistoryEntry;
import com.nexoshift.petcarehub.medicalhistory.domain.model.entities.VaccinationRecord;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.HistoryEntryType;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.PetId;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.ReporterType;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.UpcomingVaccination;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.VisibleMedicalHistory;
import com.nexoshift.petcarehub.shared.domain.model.aggregates.AuditableAbstractAggregateRoot;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Aggregate Root of Medical History (HistoriaClinica): the longitudinal record of one pet,
 * centred on the pet and not on a clinic. It is append-only: allergies, vaccinations and entries
 * are added and never changed or deleted. An allergy or vaccination entered by mistake is
 * VOIDED: it stays stored for audit but leaves the history, the reminders and the AI context. Entries only keep references to the consultations and
 * exams of the other contexts.
 */
@Entity
public class MedicalHistory extends AuditableAbstractAggregateRoot<MedicalHistory> {

  @Embedded
  @AttributeOverride(name = "petId",
      column = @Column(name = "pet_id", nullable = false, unique = true))
  private PetId petId;

  @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
  @JoinColumn(name = "medical_history_id", nullable = false, updatable = false)
  @OrderBy("id ASC")
  @Fetch(FetchMode.SUBSELECT)
  private List<Allergy> allergies = new ArrayList<>();

  @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
  @JoinColumn(name = "medical_history_id", nullable = false, updatable = false)
  @OrderBy("id ASC")
  @Fetch(FetchMode.SUBSELECT)
  private List<VaccinationRecord> vaccinations = new ArrayList<>();

  @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
  @JoinColumn(name = "medical_history_id", nullable = false, updatable = false)
  @OrderBy("id ASC")
  @Fetch(FetchMode.SUBSELECT)
  private List<MedicalHistoryEntry> entries = new ArrayList<>();

  protected MedicalHistory() {
  }

  public MedicalHistory(Long petId) {
    this.petId = new PetId(petId);
  }

  public Allergy recordAllergy(RecordAllergyCommand command, ReporterType reportedBy) {
    var allergy = new Allergy(command.allergen(), command.reaction(), command.severity(),
        command.notes(), reportedBy, command.requesterUserId());
    allergies.add(allergy);
    return allergy;
  }

  public VaccinationRecord recordVaccination(RecordVaccinationCommand command,
      Long veterinarianId, Long clinicId) {
    var vaccination = new VaccinationRecord(command.vaccineName(), command.doseNumber(),
        command.appliedOn(), command.nextDoseOn(), command.batchNumber(), command.notes(),
        veterinarianId, clinicId);
    vaccinations.add(vaccination);
    return vaccination;
  }

  /** Voids an allergy of this history (404 if it is not here, 409 if already voided). */
  public Allergy voidAllergy(Long allergyId, String reason, Long userId) {
    var allergy = allergies.stream()
        .filter(candidate -> candidate.getId() != null && candidate.getId().equals(allergyId))
        .findFirst()
        .orElseThrow(() -> new MedicalRecordNotFoundException("allergy", getPetIdValue(),
            allergyId));
    allergy.voidRecord(reason, userId);
    return allergy;
  }

  /** The vaccination, to check who may void it before calling {@link #voidVaccination}. */
  public VaccinationRecord findVaccination(Long vaccinationId) {
    return vaccinations.stream()
        .filter(candidate -> candidate.getId() != null
            && candidate.getId().equals(vaccinationId))
        .findFirst()
        .orElseThrow(() -> new MedicalRecordNotFoundException("vaccination", getPetIdValue(),
            vaccinationId));
  }

  public VaccinationRecord voidVaccination(Long vaccinationId, String reason, Long userId) {
    var vaccination = findVaccination(vaccinationId);
    vaccination.voidRecord(reason, userId);
    return vaccination;
  }

  /** Adds the completed consultation once; a repeated event is ignored. */
  public void recordConsultationCompleted(RecordConsultationCompletedCommand command) {
    if (hasEntry(HistoryEntryType.CONSULTATION_COMPLETED, command.consultationId())) {
      return;
    }
    entries.add(new MedicalHistoryEntry(HistoryEntryType.CONSULTATION_COMPLETED,
        command.consultationId(), command.consultationId(), command.clinicId(),
        command.veterinarianId(), null, command.primaryDiagnosis(), command.completedAt()));
  }

  /** Adds the validated exam result once; a repeated event is ignored. */
  public void recordExamResultValidated(RecordExamResultValidatedCommand command) {
    if (hasEntry(HistoryEntryType.EXAM_RESULT_VALIDATED, command.examId())) {
      return;
    }
    entries.add(new MedicalHistoryEntry(HistoryEntryType.EXAM_RESULT_VALIDATED,
        command.examId(), command.consultationId(), command.clinicId(), null,
        command.examType(), command.resultSummary(), command.validatedAt()));
  }

  private boolean hasEntry(HistoryEntryType type, Long referenceId) {
    return entries.stream().anyMatch(entry -> entry.refersTo(type, referenceId));
  }

  /**
   * What the requester may see. Allergies always stay: hiding one could harm the pet. Voided
   * records are left out.
   *
   * @param canSeeClinic true for the clinics whose records the requester may see
   */
  public VisibleMedicalHistory visibleTo(Predicate<Long> canSeeClinic) {
    return visibleTo(canSeeClinic, false);
  }

  /** Same, and with {@code includeVoided} also the voided allergies and vaccinations (audit). */
  public VisibleMedicalHistory visibleTo(Predicate<Long> canSeeClinic, boolean includeVoided) {
    return new VisibleMedicalHistory(getPetIdValue(),
        getAllergies().stream().filter(record -> includeVoided || !record.isVoided()).toList(),
        getVaccinations().stream()
            .filter(record -> includeVoided || !record.isVoided())
            .filter(record -> canSeeClinic.test(record.getClinicId()))
            .toList(),
        getEntries().stream().filter(entry -> canSeeClinic.test(entry.getClinicId())).toList());
  }

  /**
   * Boosters due up to {@code today + days} (overdue ones included), soonest first.
   *
   * <p>Voided doses are ignored. Only the LATEST dose of each vaccine counts (same name, ignoring case and spaces): if the
   * pet already got the booster, the old dose is no longer due. The latest dose is taken from
   * all clinics and then shown only if the requester may see that clinic, so a clinic never
   * learns about the records of another one.
   */
  public List<UpcomingVaccination> upcomingVaccinations(LocalDate today, int days,
      Predicate<Long> canSeeClinic) {
    var limit = today.plusDays(days);
    Map<String, Optional<VaccinationRecord>> latestByVaccine = vaccinations.stream()
        .filter(record -> !record.isVoided())
        .collect(Collectors.groupingBy(
            record -> record.getVaccineName().trim().toLowerCase(Locale.ROOT),
            Collectors.maxBy(Comparator.comparing(VaccinationRecord::getAppliedOn)
                .thenComparing(record -> record.getId() == null ? Long.MAX_VALUE
                    : record.getId()))));
    return latestByVaccine.values().stream()
        .flatMap(Optional::stream)
        .filter(record -> record.getNextDoseOn() != null)
        .filter(record -> !record.getNextDoseOn().isAfter(limit))
        .filter(record -> canSeeClinic.test(record.getClinicId()))
        .sorted(Comparator.comparing(VaccinationRecord::getNextDoseOn))
        .map(record -> new UpcomingVaccination(getPetIdValue(), record))
        .toList();
  }

  public Long getPetIdValue() {
    return petId.petId();
  }

  /** Active (not voided) allergies, for other contexts such as the AI assistant. */
  public List<Allergy> getActiveAllergies() {
    return allergies.stream().filter(allergy -> !allergy.isVoided()).toList();
  }

  public List<Allergy> getAllergies() {
    return List.copyOf(allergies);
  }

  /** Most recent application first. */
  public List<VaccinationRecord> getVaccinations() {
    return vaccinations.stream()
        .sorted(Comparator.comparing(VaccinationRecord::getAppliedOn).reversed())
        .toList();
  }

  /** Timeline, most recent first. */
  public List<MedicalHistoryEntry> getEntries() {
    return entries.stream()
        .sorted(Comparator.comparing(MedicalHistoryEntry::getOccurredAt).reversed())
        .toList();
  }
}
