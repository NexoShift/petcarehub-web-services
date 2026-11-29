package com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl;

import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports.ClinicalReportData;

/**
 * Port to the Profiles context for the printed clinical report only.
 * Unlike {@link ExternalProfilesService}, it returns names and contact data, so its result
 * must never be used to build an LLM prompt.
 * Implementation: facade/ReportProfilesServiceFacade.
 */
public interface ExternalReportProfilesService {

  /**
   * Clinic and veterinarian of the IAM user who confirmed the note, and the owner of the pet.
   * Each part is null when Profiles does not have it.
   */
  ReportProfiles fetchReportProfiles(Long petId, Long veterinarianUserId);

  record ReportProfiles(ClinicalReportData.Clinic clinic,
      ClinicalReportData.Veterinarian veterinarian, ClinicalReportData.Owner owner) {
  }
}
