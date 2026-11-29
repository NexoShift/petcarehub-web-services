package com.nexoshift.petcarehub.aiassistance.application.internal.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.ExternalProfilesService;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.ExternalReportProfilesService;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.ExternalReportProfilesService.ReportProfiles;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.acl.PetSummary;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports.ClinicalReportData;
import com.nexoshift.petcarehub.aiassistance.domain.model.aggregates.ClinicalAssistance;
import com.nexoshift.petcarehub.aiassistance.domain.model.commands.RequestClinicalAssistanceCommand;
import com.nexoshift.petcarehub.aiassistance.domain.model.valueobjects.DraftDecision;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Consultation 4 of pet 1, attended by the IAM user 7. */
@ExtendWith(MockitoExtension.class)
class ClinicalReportDataBuilderTest {

  private static final LocalDate DAY = LocalDate.of(2026, 11, 27);

  @Mock ExternalProfilesService profilesService;
  @Mock ExternalReportProfilesService reportProfilesService;

  private ClinicalAssistance assistance() {
    var assistance = new ClinicalAssistance(
        new RequestClinicalAssistanceCommand(4L, 1L, 7L, "Rascado en orejas", List.of()));
    assistance.startGeneration();
    assistance.completeWith("s", "o", "a", "p", List.of("revisar peso"), "gpt-5.4-mini");
    return assistance;
  }

  @Test
  void joinsTheClinicTheVeterinarianThePatientAndTheOwner() {
    when(reportProfilesService.fetchReportProfiles(1L, 7L)).thenReturn(new ReportProfiles(
        new ClinicalReportData.Clinic("San Martín", "20601234567", "Av. Primavera 1", "01 1"),
        new ClinicalReportData.Veterinarian("Lucía Ramírez", "12345", "Dermatología"),
        new ClinicalReportData.Owner("Carlos Mendoza", "987654321", "c@example.com")));
    when(profilesService.fetchPetSummary(1L)).thenReturn(Optional.of(
        new PetSummary(1L, "Rocky", "Perro", "Bulldog", "macho", 38, "no registrado")));
    var assistance = assistance();

    var data = new ClinicalReportDataBuilder(profilesService, reportProfilesService)
        .build(assistance, assistance.getDrafts().getFirst(), DraftDecision.ACCEPTED, DAY);

    assertThat(data.consultationId()).isEqualTo(4L);
    assertThat(data.clinic().name()).isEqualTo("San Martín");
    assertThat(data.veterinarian().licenseNumber()).isEqualTo("12345");
    assertThat(data.owner().fullName()).isEqualTo("Carlos Mendoza");
    assertThat(data.patient()).isEqualTo(new ClinicalReportData.Patient("Rocky", "Perro",
        "Bulldog", "Macho", "3 años y 2 meses"));
    assertThat(data.reason()).isEqualTo("Rascado en orejas");
    assertThat(data.soap()).isEqualTo(ClinicalReportData.Soap.of("s", "o", "a", "p"));
    assertThat(data.warnings()).containsExactly("revisar peso");
    assertThat(data.edited()).isFalse();
  }

  @Test
  void missingProfilesDoNotBlockTheReport() {
    when(reportProfilesService.fetchReportProfiles(1L, 7L))
        .thenReturn(new ReportProfiles(null, null, null));
    when(profilesService.fetchPetSummary(1L)).thenReturn(Optional.empty());
    var assistance = assistance();

    var data = new ClinicalReportDataBuilder(profilesService, reportProfilesService)
        .build(assistance, assistance.getDrafts().getFirst(), DraftDecision.ACCEPTED, DAY);

    assertThat(data.clinic().name()).isEqualTo("Clínica veterinaria");
    assertThat(data.veterinarian().fullName()).isEqualTo("Médico veterinario");
    assertThat(data.owner().fullName()).isEqualTo("No registrado");
    assertThat(data.patient().name()).isEqualTo("Paciente 1");
  }

  @Test
  void ageIsWrittenInYearsAndMonths() {
    assertThat(ClinicalReportDataBuilder.ageText(8)).isEqualTo("8 meses");
    assertThat(ClinicalReportDataBuilder.ageText(12)).isEqualTo("1 año");
    assertThat(ClinicalReportDataBuilder.ageText(13)).isEqualTo("1 año y 1 mes");
    assertThat(ClinicalReportDataBuilder.ageText(24)).isEqualTo("2 años");
    assertThat(ClinicalReportDataBuilder.ageText(null)).isEqualTo("No registrado");
  }
}
