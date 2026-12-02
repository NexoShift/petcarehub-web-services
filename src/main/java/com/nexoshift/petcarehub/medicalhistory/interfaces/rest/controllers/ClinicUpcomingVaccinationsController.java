package com.nexoshift.petcarehub.medicalhistory.interfaces.rest.controllers;

import com.nexoshift.petcarehub.iam.infrastructure.authorization.sfs.model.UserDetailsImpl;
import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.GetUpcomingVaccinationsByClinicIdQuery;
import com.nexoshift.petcarehub.medicalhistory.domain.model.queries.UpcomingVaccinationsWindow;
import com.nexoshift.petcarehub.medicalhistory.domain.services.MedicalHistoryQueryService;
import com.nexoshift.petcarehub.medicalhistory.interfaces.rest.resources.UpcomingVaccinationResource;
import com.nexoshift.petcarehub.medicalhistory.interfaces.rest.transform.UpcomingVaccinationResourceFromValueAssembler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Vaccination reminders of a clinic: which patients need a booster soon. */
@RestController
@RequestMapping(value = "/api/v1/clinics/{clinicId}/upcoming-vaccinations",
    produces = MediaType.APPLICATION_JSON_VALUE)
@PreAuthorize("hasRole('VETERINARIAN')")
@Tag(name = "Medical History",
    description = "Longitudinal record of a pet: allergies, vaccinations and timeline")
public class ClinicUpcomingVaccinationsController {

  private final MedicalHistoryQueryService queryService;

  public ClinicUpcomingVaccinationsController(MedicalHistoryQueryService queryService) {
    this.queryService = queryService;
  }

  @GetMapping
  @Operation(summary = "Boosters due in the next days (default 30, max 365) of the vaccines "
      + "applied in the clinic, for its current patients (veterinarians of the clinic)")
  public ResponseEntity<List<UpcomingVaccinationResource>> getUpcomingVaccinations(
      @PathVariable Long clinicId,
      @RequestParam(defaultValue = "" + UpcomingVaccinationsWindow.DEFAULT_DAYS) int days,
      @AuthenticationPrincipal UserDetailsImpl currentUser) {
    var upcoming = queryService.handle(
        new GetUpcomingVaccinationsByClinicIdQuery(clinicId, currentUser.getId(), days));
    return ResponseEntity.ok(upcoming.stream()
        .map(UpcomingVaccinationResourceFromValueAssembler::toResource).toList());
  }
}
