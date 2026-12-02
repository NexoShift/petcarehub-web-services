package com.nexoshift.petcarehub.medicalhistory.interfaces.rest;

import com.nexoshift.petcarehub.support.PetCareApiClient;
import com.nexoshift.petcarehub.support.PetCareApiClient.ClinicSetup;
import com.nexoshift.petcarehub.support.PetCareApiClient.OwnerSetup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Próximas vacunas de una mascota y de una clínica, con IAM y Profiles reales (perfil test, H2).
 */
@SpringBootTest(properties = "spring.profiles.active=test")
class UpcomingVaccinationsIntegrationTest {

  private static final LocalDate TODAY = LocalDate.now(ZoneId.of("America/Lima"));

  @Autowired
  private WebApplicationContext context;

  private PetCareApiClient api;
  private ClinicSetup clinic;
  private OwnerSetup owner;

  @BeforeEach
  void setUp() throws Exception {
    api = new PetCareApiClient(MockMvcBuilders.webAppContextSetup(context)
        .apply(SecurityMockMvcConfigurers.springSecurity()).build());
    clinic = api.clinicWithVeterinarian();
    owner = api.ownerWithPet();
    api.registerPatient(clinic, owner.petId());
  }

  private String vet() {
    return clinic.holder().token();
  }

  private String petUpcoming(long petId) {
    return "/api/v1/pets/" + petId + "/medical-history/upcoming-vaccinations";
  }

  private String clinicUpcoming() {
    return "/api/v1/clinics/" + clinic.clinicId() + "/upcoming-vaccinations";
  }

  private void vaccinate(long petId, String name, LocalDate appliedOn, LocalDate next)
      throws Exception {
    var reply = api.send(HttpMethod.POST, "/api/v1/pets/" + petId + "/medical-history/vaccinations",
        vet(), """
            {"vaccineName": "%s", "doseNumber": 1, "appliedOn": "%s", "nextDoseOn": "%s"}"""
            .formatted(name, appliedOn, next));
    assertThat(reply.status()).as(reply.body()).isEqualTo(201);
  }

  @Test
  @DisplayName("The owner sees boosters due in 30 days and overdue ones, soonest first")
  void petReminders() throws Exception {
    vaccinate(owner.petId(), "Rabies", TODAY.minusYears(1), TODAY.plusDays(10));
    vaccinate(owner.petId(), "Parvovirus", TODAY.minusYears(1), TODAY.minusDays(4));
    vaccinate(owner.petId(), "Leptospirosis", TODAY.minusDays(1), TODAY.plusDays(100));

    var reply = api.send(HttpMethod.GET, petUpcoming(owner.petId()), owner.owner().token(), null);

    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).startsWith("[{\"petId\":" + owner.petId())
        .contains("\"vaccineName\":\"Parvovirus\"", "\"overdue\":true", "\"daysUntilDue\":-4",
            "\"vaccineName\":\"Rabies\"", "\"daysUntilDue\":10")
        .doesNotContain("Leptospirosis");
    assertThat(reply.body().indexOf("Parvovirus")).isLessThan(reply.body().indexOf("Rabies"));

    var longer = api.send(HttpMethod.GET, petUpcoming(owner.petId()) + "?days=120", vet(), null);
    assertThat(longer.status()).isEqualTo(200);
    assertThat(longer.body()).contains("Leptospirosis");
  }

  @Test
  @DisplayName("No vaccinations is an empty list; days outside 1..365 is 400; strangers get 403")
  void petRules() throws Exception {
    var stranger = api.ownerWithPet();

    var empty = api.send(HttpMethod.GET, petUpcoming(owner.petId()), owner.owner().token(), null);
    assertThat(empty.status()).isEqualTo(200);
    assertThat(empty.body()).isEqualTo("[]");
    assertThat(api.send(HttpMethod.GET, petUpcoming(owner.petId()) + "?days=0",
        owner.owner().token(), null).status()).isEqualTo(400);
    assertThat(api.send(HttpMethod.GET, petUpcoming(owner.petId()) + "?days=366",
        owner.owner().token(), null).status()).isEqualTo(400);
    assertThat(api.send(HttpMethod.GET, petUpcoming(owner.petId()), stranger.owner().token(),
        null).status()).isEqualTo(403);
  }

  @Test
  @DisplayName("The clinic sees the boosters of its patients; other clinics get 403")
  void clinicReminders() throws Exception {
    var second = api.ownerWithPet();
    api.registerPatient(clinic, second.petId());
    vaccinate(owner.petId(), "Rabies", TODAY.minusYears(1), TODAY.plusDays(15));
    vaccinate(second.petId(), "Parvovirus", TODAY.minusYears(1), TODAY.plusDays(3));
    var colleague = api.addVeterinarian(clinic);
    var otherClinic = api.clinicWithVeterinarian();

    var reply = api.send(HttpMethod.GET, clinicUpcoming(), colleague.member().token(), null);

    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).startsWith("[{\"petId\":" + second.petId())
        .contains("\"petId\":" + owner.petId(), "\"clinicId\":" + clinic.clinicId());
    assertThat(api.send(HttpMethod.GET, clinicUpcoming(), otherClinic.holder().token(), null)
        .status()).isEqualTo(403);
    assertThat(api.send(HttpMethod.GET, clinicUpcoming(), owner.owner().token(), null)
        .status()).isEqualTo(403);
  }

  @Test
  @DisplayName("A discharged patient leaves the clinic reminders")
  void dischargedPatient() throws Exception {
    vaccinate(owner.petId(), "Rabies", TODAY.minusYears(1), TODAY.plusDays(15));
    assertThat(api.send(HttpMethod.PUT, "/api/v1/clinics/" + clinic.clinicId() + "/patients/"
        + owner.petId() + "/discharge", vet(), null).status()).isEqualTo(200);

    var reply = api.send(HttpMethod.GET, clinicUpcoming(), vet(), null);

    assertThat(reply.status()).isEqualTo(200);
    assertThat(reply.body()).isEqualTo("[]");
  }
}
