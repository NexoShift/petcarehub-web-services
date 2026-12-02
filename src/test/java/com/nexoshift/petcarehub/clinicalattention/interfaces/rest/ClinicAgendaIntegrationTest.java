package com.nexoshift.petcarehub.clinicalattention.interfaces.rest;

import com.nexoshift.petcarehub.support.PetCareApiClient;
import com.nexoshift.petcarehub.support.PetCareApiClient.ClinicSetup;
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
 * Agenda de la clínica: GET /clinical-consultations?clinicId=X[&status=...], con IAM y Profiles
 * reales (perfil test, H2).
 */
@SpringBootTest(properties = "spring.profiles.active=test")
class ClinicAgendaIntegrationTest {

  private static final String BASE = "/api/v1/clinical-consultations";

  @Autowired
  private WebApplicationContext context;

  private PetCareApiClient api;
  private ClinicSetup clinic;

  @BeforeEach
  void setUp() throws Exception {
    api = new PetCareApiClient(MockMvcBuilders.webAppContextSetup(context)
        .apply(SecurityMockMvcConfigurers.springSecurity()).build());
    clinic = api.clinicWithVeterinarian();
  }

  /** A new pet of a new owner, registered as patient, with a consultation (started or not). */
  private long consultation(boolean start) throws Exception {
    var owner = api.ownerWithPet();
    api.registerPatient(clinic, owner.petId());
    var created = api.send(HttpMethod.POST, BASE, clinic.holder().token(), """
        {"petId": %d, "clinicId": %d, "reason": "Check-up"}"""
        .formatted(owner.petId(), clinic.clinicId()));
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    var id = created.number("id");
    if (start) {
      assertThat(api.send(HttpMethod.PUT, BASE + "/" + id + "/start", clinic.holder().token(),
          null).status()).isEqualTo(200);
    }
    return id;
  }

  private String agenda(String query) {
    return BASE + "?clinicId=" + clinic.clinicId() + query;
  }

  @Test
  @DisplayName("Any vet of the clinic sees its agenda, newest first, and can filter by status")
  void agenda() throws Exception {
    var waiting = consultation(false);
    var attending = consultation(true);
    var colleague = api.addVeterinarian(clinic);

    var all = api.send(HttpMethod.GET, agenda(""), colleague.member().token(), null);
    assertThat(all.status()).as(all.body()).isEqualTo(200);
    assertThat(all.body()).startsWith("[{\"id\":" + attending + ",")
        .contains("{\"id\":" + waiting + ",");

    var room = api.send(HttpMethod.GET, agenda("&status=CREATED"), colleague.member().token(),
        null);
    assertThat(room.status()).isEqualTo(200);
    assertThat(room.body()).contains("{\"id\":" + waiting + ",")
        .doesNotContain("{\"id\":" + attending + ",");
  }

  @Test
  @DisplayName("A clinic without consultations has an empty agenda")
  void emptyAgenda() throws Exception {
    var reply = api.send(HttpMethod.GET, agenda(""), clinic.holder().token(), null);

    assertThat(reply.status()).isEqualTo(200);
    assertThat(reply.body()).isEqualTo("[]");
  }

  @Test
  @DisplayName("Vets of other clinics and owners get 403; an unknown status is 400")
  void forbiddenAndBadStatus() throws Exception {
    consultation(false);
    var otherClinic = api.clinicWithVeterinarian();
    var owner = api.ownerWithPet();

    assertThat(api.send(HttpMethod.GET, agenda(""), otherClinic.holder().token(), null)
        .status()).isEqualTo(403);
    assertThat(api.send(HttpMethod.GET, agenda(""), owner.owner().token(), null).status())
        .isEqualTo(403);
    assertThat(api.send(HttpMethod.GET, agenda("&status=LOST"), clinic.holder().token(), null)
        .status()).isEqualTo(400);
  }
}
