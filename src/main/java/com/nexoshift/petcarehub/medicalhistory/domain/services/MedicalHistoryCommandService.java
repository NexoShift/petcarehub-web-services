package com.nexoshift.petcarehub.medicalhistory.domain.services;

import com.nexoshift.petcarehub.medicalhistory.domain.model.aggregates.MedicalHistory;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordAllergyCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordConsultationCompletedCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordExamResultValidatedCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.RecordVaccinationCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.VoidAllergyCommand;
import com.nexoshift.petcarehub.medicalhistory.domain.model.commands.VoidVaccinationCommand;

public interface MedicalHistoryCommandService {

  MedicalHistory handle(RecordAllergyCommand command);

  MedicalHistory handle(RecordVaccinationCommand command);

  void handle(RecordConsultationCompletedCommand command);

  void handle(RecordExamResultValidatedCommand command);

  /** The owner who reported it, or any treating veterinarian. */
  MedicalHistory handle(VoidAllergyCommand command);

  /** Only a treating veterinarian of the clinic that recorded it. */
  MedicalHistory handle(VoidVaccinationCommand command);
}
