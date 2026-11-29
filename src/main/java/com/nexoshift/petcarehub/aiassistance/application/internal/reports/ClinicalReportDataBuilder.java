package com.nexoshift.petcarehub.aiassistance.application.internal.reports;

import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.ExternalProfilesService;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.ExternalReportProfilesService;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.PetSummary;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports.ClinicalReportData;
import com.nexoshift.petcarehub.aiassistance.domain.model.aggregates.ClinicalAssistance;
import com.nexoshift.petcarehub.aiassistance.domain.model.entities.SoapDraft;
import com.nexoshift.petcarehub.aiassistance.domain.model.valueobjects.DraftDecision;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/**
 * Gathers what the confirmed report shows. Missing profile data never blocks the report:
 * the field says "No registrado" and the vet can complete the profile later.
 */
@Component
public class ClinicalReportDataBuilder {

  static final String MISSING = "No registrado";

  private final ExternalProfilesService profilesService;
  private final ExternalReportProfilesService reportProfilesService;

  public ClinicalReportDataBuilder(ExternalProfilesService profilesService,
      ExternalReportProfilesService reportProfilesService) {
    this.profilesService = profilesService;
    this.reportProfilesService = reportProfilesService;
  }

  public ClinicalReportData build(ClinicalAssistance assistance, SoapDraft draft,
      DraftDecision decision, LocalDate date) {
    var parties = reportProfilesService.fetchReportProfiles(assistance.getPetId(),
        assistance.getVeterinarianId());
    var patient = profilesService.fetchPetSummary(assistance.getPetId())
        .map(ClinicalReportDataBuilder::toPatient)
        .orElse(new ClinicalReportData.Patient("Paciente " + assistance.getPetId(),
            MISSING, MISSING, MISSING, MISSING));
    var clinic = parties.clinic() == null
        ? new ClinicalReportData.Clinic("Clínica veterinaria", null, null, null)
        : parties.clinic();
    var veterinarian = parties.veterinarian() == null
        ? new ClinicalReportData.Veterinarian("Médico veterinario", null, null)
        : parties.veterinarian();
    var owner = parties.owner() == null
        ? new ClinicalReportData.Owner(MISSING, null, null)
        : parties.owner();
    var edited = decision == DraftDecision.EDITED;
    var soap = edited
        ? ClinicalReportData.Soap.parse(draft.finalText())
        : ClinicalReportData.Soap.of(draft.getSubjective(), draft.getObjective(),
            draft.getAssessment(), draft.getPlan());
    return new ClinicalReportData(assistance.getConsultationId(), date, clinic, veterinarian,
        patient, owner, assistance.getCurrentReason(), soap, draft.getWarnings(), edited,
        draft.getModel());
  }

  private static ClinicalReportData.Patient toPatient(PetSummary pet) {
    return new ClinicalReportData.Patient(orMissing(pet.name()), orMissing(pet.species()),
        orMissing(pet.breed()), sexText(pet.sex()), ageText(pet.ageInMonths()));
  }

  /** 14 -> "1 año y 2 meses"; 8 -> "8 meses"; 24 -> "2 años". */
  static String ageText(Integer months) {
    if (months == null) {
      return MISSING;
    }
    int years = months / 12;
    int rest = months % 12;
    var yearsText = years == 1 ? "1 año" : years + " años";
    var monthsText = rest == 1 ? "1 mes" : rest + " meses";
    if (years == 0) {
      return monthsText;
    }
    return rest == 0 ? yearsText : yearsText + " y " + monthsText;
  }

  private static String sexText(String sex) {
    if (sex == null || sex.isBlank() || sex.startsWith("sexo no")) {
      return MISSING;
    }
    return Character.toUpperCase(sex.charAt(0)) + sex.substring(1);
  }

  private static String orMissing(String value) {
    return value == null || value.isBlank() ? MISSING : value;
  }
}
