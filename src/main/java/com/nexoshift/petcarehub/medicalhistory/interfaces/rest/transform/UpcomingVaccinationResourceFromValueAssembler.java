package com.nexoshift.petcarehub.medicalhistory.interfaces.rest.transform;

import com.nexoshift.petcarehub.medicalhistory.domain.model.valueobjects.UpcomingVaccination;
import com.nexoshift.petcarehub.medicalhistory.interfaces.rest.resources.UpcomingVaccinationResource;

import java.time.LocalDate;
import java.time.ZoneId;

public final class UpcomingVaccinationResourceFromValueAssembler {

  private static final ZoneId LIMA = ZoneId.of("America/Lima");

  private UpcomingVaccinationResourceFromValueAssembler() {
  }

  public static UpcomingVaccinationResource toResource(UpcomingVaccination upcoming) {
    var today = LocalDate.now(LIMA);
    var vaccination = upcoming.vaccination();
    return new UpcomingVaccinationResource(upcoming.petId(), vaccination.getId(),
        vaccination.getVaccineName(), vaccination.getDoseNumber(), vaccination.getAppliedOn(),
        vaccination.getNextDoseOn(), vaccination.getClinicId(), upcoming.isOverdue(today),
        upcoming.daysUntilDue(today));
  }
}
