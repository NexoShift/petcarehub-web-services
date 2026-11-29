package com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.facade;

import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.ExternalReportProfilesService;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports.ClinicalReportData;
import com.nexoshift.petcarehub.profiles.interfaces.acl.ProfileContextFacade;
import org.springframework.stereotype.Service;

/**
 * Clinic, veterinarian and owner from the Profiles context (ACL), for the printed report.
 */
@Service
public class ReportProfilesServiceFacade implements ExternalReportProfilesService {

  private final ProfileContextFacade profileContextFacade;

  public ReportProfilesServiceFacade(ProfileContextFacade profileContextFacade) {
    this.profileContextFacade = profileContextFacade;
  }

  @Override
  public ReportProfiles fetchReportProfiles(Long petId, Long veterinarianUserId) {
    var veterinarian = profileContextFacade.fetchVeterinarianSnapshotByUserId(veterinarianUserId);
    var clinic = veterinarian
        .flatMap(vet -> profileContextFacade.fetchClinicSnapshot(vet.clinicId()))
        .map(c -> new ClinicalReportData.Clinic(c.name(), c.ruc(), c.address(), c.phoneNumber()))
        .orElse(null);
    var vet = veterinarian
        .map(v -> new ClinicalReportData.Veterinarian(fullName(v.firstName(), v.lastName()),
            v.licenseNumber(), v.specialty()))
        .orElse(null);
    var owner = profileContextFacade.fetchPetOwnerSnapshotByPetId(petId)
        .map(o -> new ClinicalReportData.Owner(fullName(o.firstName(), o.lastName()),
            o.phoneNumber(), o.email()))
        .orElse(null);
    return new ReportProfiles(clinic, vet, owner);
  }

  private static String fullName(String firstName, String lastName) {
    var name = ((firstName == null ? "" : firstName.strip()) + " "
        + (lastName == null ? "" : lastName.strip())).strip();
    return name.isEmpty() ? null : name;
  }
}
