package com.nexoshift.petcarehub.medicalhistory.application.internal.queryservices;

import com.nexoshift.petcarehub.medicalhistory.application.internal.access.MedicalHistoryAccessGuard;
import com.nexoshift.petcarehub.medicalhistory.domain.model.aggregates.MedicalHistory;
import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.GetMedicalHistoryByPetIdQuery;
import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.GetUpcomingVaccinationsByClinicIdQuery;
import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.GetUpcomingVaccinationsByPetIdQuery;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.UpcomingVaccination;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.VisibleMedicalHistory;
import com.nexoshift.petcarehub.medicalhistory.domain.services.MedicalHistoryQueryService;
import com.nexoshift.petcarehub.medicalhistory.infrastructure.persistence.jpa.repositories.MedicalHistoryRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MedicalHistoryQueryServiceImpl implements MedicalHistoryQueryService {

  /** "Today" for due dates is the day in Peru, not in the server (Azure runs in UTC). */
  private static final ZoneId LIMA = ZoneId.of("America/Lima");

  private final MedicalHistoryRepository repository;
  private final MedicalHistoryAccessGuard accessGuard;

  public MedicalHistoryQueryServiceImpl(MedicalHistoryRepository repository,
                                        MedicalHistoryAccessGuard accessGuard) {
    this.repository = repository;
    this.accessGuard = accessGuard;
  }

  @Override
  @Transactional(readOnly = true)
  public VisibleMedicalHistory handle(GetMedicalHistoryByPetIdQuery query) {
    var canSeeClinic = accessGuard.requireVisibleClinics(query.requesterUserId(), query.petId());
    return repository.findByPetId(query.petId())
        .orElseGet(() -> new MedicalHistory(query.petId()))
        .visibleTo(canSeeClinic, query.includeVoided());
  }

  @Override
  @Transactional(readOnly = true)
  public List<UpcomingVaccination> handle(GetUpcomingVaccinationsByPetIdQuery query) {
    var canSeeClinic = accessGuard.requireVisibleClinics(query.requesterUserId(), query.petId());
    return repository.findByPetId(query.petId())
        .map(history -> history.upcomingVaccinations(today(), query.days(), canSeeClinic))
        .orElse(List.of());
  }

  @Override
  @Transactional(readOnly = true)
  public List<UpcomingVaccination> handle(GetUpcomingVaccinationsByClinicIdQuery query) {
    accessGuard.requireVeterinarianOfClinic(query.requesterUserId(), query.clinicId());
    var today = today();
    return repository.findAllWithVaccinationsAppliedInClinic(query.clinicId()).stream()
        // A discharged pet is no longer this clinic's business.
        .filter(history -> accessGuard.isPatientOfClinic(query.clinicId(),
            history.getPetIdValue()))
        .flatMap(history -> history.upcomingVaccinations(today, query.days(),
            query.clinicId()::equals).stream())
        .sorted(Comparator.comparing(UpcomingVaccination::dueOn)
            .thenComparing(UpcomingVaccination::petId))
        .toList();
  }

  private static LocalDate today() {
    return LocalDate.now(LIMA);
  }
}
