package com.nexoshift.petcarehub.medicalhistory.domain.services;

import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.GetMedicalHistoryByPetIdQuery;
import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.GetUpcomingVaccinationsByClinicIdQuery;
import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.GetUpcomingVaccinationsByPetIdQuery;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.UpcomingVaccination;
import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.VisibleMedicalHistory;
import java.util.List;

public interface MedicalHistoryQueryService {

  /**
   * A pet without records yet gets an empty history (it is not stored). A veterinarian sees
   * the records of other clinics only while the owner's access grant is active.
   */
  VisibleMedicalHistory handle(GetMedicalHistoryByPetIdQuery query);

  /** Boosters of one pet, soonest first. Same access as the history. */
  List<UpcomingVaccination> handle(GetUpcomingVaccinationsByPetIdQuery query);

  /** Boosters of the current patients of a clinic for the vaccines it applied, soonest first. */
  List<UpcomingVaccination> handle(GetUpcomingVaccinationsByClinicIdQuery query);
}
