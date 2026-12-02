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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Anular alergias y vacunas registradas por error, con IAM y Profiles reales (perfil test, H2).
 */
@SpringBootTest(properties = "spring.profiles.active=test")
class VoidMedicalRecordsIntegrationTest {

  private static final String REASON = "{\"reason\": \"Registered by mistake\"}";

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

  private String history() {
    return "/api/v1/pets/" + owner.petId() + "/medical-history";
  }

  private String vet() {
    return clinic.holder().token();
  }

  private String ownerToken() {
    return owner.owner().token();
  }

  private long allergy(String token, String allergen) throws Exception {
    var reply = api.send(HttpMethod.POST, history() + "/allergies", token, """
        {"allergen": "%s", "severity": "MILD"}""".formatted(allergen));
    assertThat(reply.status()).as(reply.body()).isEqualTo(201);
    return Long.parseLong(PetCareApiClient.extract(reply.body(),
        "\\{\"id\":(\\d+),\"allergen\":\"" + allergen + "\""));
  }

  private long vaccination(String token) throws Exception {
    var reply = api.send(HttpMethod.POST, history() + "/vaccinations", token, """
        {"vaccineName": "Rabies", "doseNumber": 1, "appliedOn": "%s", "nextDoseOn": "%s"}"""
        .formatted(LocalDate.now().minusDays(1), LocalDate.now().plusDays(10)));
    assertThat(reply.status()).as(reply.body()).isEqualTo(201);
    return Long.parseLong(PetCareApiClient.extract(reply.body(),
        "\\{\"id\":(\\d+),\"vaccineName\":\"Rabies\""));
  }

  @Test
  @DisplayName("The owner voids an allergy they reported: it leaves the history but stays for audit")
  void ownerVoidsOwnAllergy() throws Exception {
    var id = allergy(ownerToken(), "Chicken");

    var reply = api.send(HttpMethod.PUT, history() + "/allergies/" + id + "/void", ownerToken(),
        REASON);

    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).doesNotContain("Chicken");
    var audit = api.send(HttpMethod.GET, history() + "?includeVoided=true", vet(), null);
    assertThat(audit.body()).contains("Chicken", "\"voidReason\":\"Registered by mistake\"",
        "\"voidedAt\":\"");
    assertThat(api.send(HttpMethod.PUT, history() + "/allergies/" + id + "/void", ownerToken(),
        REASON).status()).isEqualTo(409);
  }

  @Test
  @DisplayName("The owner cannot void an allergy the vet recorded; the vet can void any allergy")
  void whoVoidsAllergies() throws Exception {
    var byVet = allergy(vet(), "Penicillin");
    var byOwner = allergy(ownerToken(), "Chicken");

    assertThat(api.send(HttpMethod.PUT, history() + "/allergies/" + byVet + "/void",
        ownerToken(), REASON).status()).isEqualTo(403);
    assertThat(api.send(HttpMethod.PUT, history() + "/allergies/" + byOwner + "/void", vet(),
        REASON).status()).isEqualTo(200);
  }

  @Test
  @DisplayName("The reason is required (400) and an unknown record is 404")
  void reasonAndUnknown() throws Exception {
    var id = allergy(ownerToken(), "Chicken");

    assertThat(api.send(HttpMethod.PUT, history() + "/allergies/" + id + "/void", ownerToken(),
        "{\"reason\": \" \"}").status()).isEqualTo(400);
    assertThat(api.send(HttpMethod.PUT, history() + "/allergies/" + id + "/void", ownerToken(),
        "{}").status()).isEqualTo(400);
    assertThat(api.send(HttpMethod.PUT, history() + "/allergies/999999/void", ownerToken(),
        REASON).status()).isEqualTo(404);
    assertThat(api.send(HttpMethod.PUT, history() + "/vaccinations/999999/void", vet(),
        REASON).status()).isEqualTo(404);
  }

  @Test
  @DisplayName("The vet of the clinic voids a vaccination: out of the history and the reminders")
  void voidVaccination() throws Exception {
    var id = vaccination(vet());

    var reply = api.send(HttpMethod.PUT, history() + "/vaccinations/" + id + "/void", vet(),
        REASON);

    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).contains("\"vaccinations\":[]");
    assertThat(api.send(HttpMethod.GET, history() + "/upcoming-vaccinations", ownerToken(), null)
        .body()).isEqualTo("[]");
  }

  @Test
  @DisplayName("Only a vet of the clinic that recorded the vaccination can void it")
  void whoVoidsVaccinations() throws Exception {
    var id = vaccination(vet());
    var otherClinic = api.clinicWithVeterinarian();
    api.registerPatient(otherClinic, owner.petId());

    assertThat(api.send(HttpMethod.PUT, history() + "/vaccinations/" + id + "/void",
        otherClinic.holder().token(), REASON).status()).isEqualTo(403);
    assertThat(api.send(HttpMethod.PUT, history() + "/vaccinations/" + id + "/void",
        ownerToken(), REASON).status()).isEqualTo(403);
  }
}
