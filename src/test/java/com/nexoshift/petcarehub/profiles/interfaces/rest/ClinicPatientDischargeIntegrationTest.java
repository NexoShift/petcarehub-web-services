package com.nexoshift.petcarehub.profiles.interfaces.rest;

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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dar de alta (retirar) a un paciente: PUT /clinics/{clinicId}/patients/{petId}/discharge, con
 * IAM, Profiles y Clinical Attention reales (perfil test, H2).
 */
@SpringBootTest(properties = "spring.profiles.active=test")
class ClinicPatientDischargeIntegrationTest {

  private static final String CONSULTATIONS = "/api/v1/clinical-consultations";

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

  private String admin() {
    return clinic.holder().token();
  }

  private String patients() {
    return "/api/v1/clinics/" + clinic.clinicId() + "/patients";
  }

  private String discharge() {
    return patients() + "/" + owner.petId() + "/discharge";
  }

  private int createConsultation() throws Exception {
    return api.send(HttpMethod.POST, CONSULTATIONS, admin(), """
        {"petId": %d, "clinicId": %d, "reason": "Check-up"}"""
        .formatted(owner.petId(), clinic.clinicId())).status();
  }

  @Test
  @DisplayName("The admin discharges a patient: 200 with when and why, and the clinic loses access")
  void dischargesPatient() throws Exception {
    var reply = api.send(HttpMethod.PUT, discharge(), admin(),
        "{\"reason\": \"The owner moved to Arequipa\"}");

    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).contains("\"petId\":" + owner.petId(), "\"dischargedAt\":\"",
        "\"dischargeReason\":\"The owner moved to Arequipa\"");

    var list = api.send(HttpMethod.GET, patients(), admin(), null);
    assertThat(list.status()).isEqualTo(200);
    assertThat(list.body()).doesNotContain("\"id\":" + owner.petId() + ",");
    assertThat(api.send(HttpMethod.GET,
        "/api/v1/pets/" + owner.petId() + "/clinical-consultations", admin(), null).status())
        .isEqualTo(403);
    assertThat(createConsultation()).isEqualTo(422);
  }

  @Test
  @DisplayName("The reason is optional; a pet that is not an active patient is 404")
  void dischargeWithoutReason() throws Exception {
    var reply = api.send(HttpMethod.PUT, discharge(), admin(), null);

    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).contains("\"dischargeReason\":null");
    assertThat(api.send(HttpMethod.PUT, discharge(), admin(), null).status()).isEqualTo(404);
    assertThat(api.send(HttpMethod.PUT, patients() + "/999999/discharge", admin(), null)
        .status()).isEqualTo(404);
  }

  @Test
  @DisplayName("A patient with an open consultation in the clinic cannot be discharged (409)")
  void openConsultation() throws Exception {
    assertThat(createConsultation()).isEqualTo(201);

    assertThat(api.send(HttpMethod.PUT, discharge(), admin(), null).status()).isEqualTo(409);
  }

  @Test
  @DisplayName("Only the admin of that clinic: a plain vet, another clinic and the owner get 403")
  void onlyClinicAdmin() throws Exception {
    var colleague = api.addVeterinarian(clinic);
    var otherClinic = api.clinicWithVeterinarian();

    assertThat(api.send(HttpMethod.PUT, discharge(), colleague.member().token(), null).status())
        .isEqualTo(403);
    assertThat(api.send(HttpMethod.PUT, discharge(), otherClinic.holder().token(), null)
        .status()).isEqualTo(403);
    assertThat(api.send(HttpMethod.PUT, discharge(), owner.owner().token(), null).status())
        .isEqualTo(403);
  }

  @Test
  @DisplayName("A reason longer than 500 characters is 400")
  void reasonTooLong() throws Exception {
    assertThat(api.send(HttpMethod.PUT, discharge(), admin(),
        "{\"reason\": \"" + "x".repeat(501) + "\"}").status()).isEqualTo(400);
  }

  @Test
  @DisplayName("Registering the pet again with its code readmits it (same link, active again)")
  void readmits() throws Exception {
    var first = api.send(HttpMethod.PUT, discharge(), admin(), null);
    var linkId = first.number("id");

    var again = api.send(HttpMethod.POST, patients(), admin(),
        "{\"petId\": %d, \"petCode\": \"%s\"}".formatted(owner.petId(),
            api.petCode(owner.petId())));

    assertThat(again.status()).as(again.body()).isEqualTo(201);
    assertThat(again.number("id")).isEqualTo(linkId);
    assertThat(again.body()).contains("\"dischargedAt\":null");
    assertThat(api.send(HttpMethod.GET, patients(), admin(), null).body())
        .contains("\"id\":" + owner.petId() + ",");
    assertThat(createConsultation()).isEqualTo(201);
    assertThat(api.send(HttpMethod.POST, patients(), admin(),
        "{\"petId\": %d, \"petCode\": \"%s\"}".formatted(owner.petId(),
            api.petCode(owner.petId()))).status()).isEqualTo(409);
  }
}
