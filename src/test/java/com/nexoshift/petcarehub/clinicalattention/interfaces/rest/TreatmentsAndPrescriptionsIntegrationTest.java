package com.nexoshift.petcarehub.clinicalattention.interfaces.rest;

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
 * Tratamientos y recetas de una consulta, con IAM y Profiles reales (perfil test, H2).
 */
@SpringBootTest(properties = "spring.profiles.active=test")
class TreatmentsAndPrescriptionsIntegrationTest {

  private static final String BASE = "/api/v1/clinical-consultations";

  private static final String PRESCRIPTION_BODY = """
      {"generalInstruction": "Return if vomiting continues",
       "medications": [
         {"name": "Metronidazole 250 mg", "dosage": "1 tablet", "frequency": "Every 12 hours",
          "duration": "7 days", "indication": "Give with food"},
         {"name": "Omeprazole 10 mg", "dosage": "1 tablet", "frequency": "Every 24 hours",
          "duration": "5 days"}]}""";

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

  private long consultation(boolean start) throws Exception {
    var created = api.send(HttpMethod.POST, BASE, vet(), """
        {"petId": %d, "clinicId": %d, "consultingRoomId": %d, "reason": "Vomits"}"""
        .formatted(owner.petId(), clinic.clinicId(), clinic.consultingRoomId()));
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    var id = created.number("id");
    if (start) {
      assertThat(api.send(HttpMethod.PUT, BASE + "/" + id + "/start", vet(), null).status())
          .isEqualTo(200);
    }
    return id;
  }

  private String treatmentBody(LocalDate start, LocalDate end) {
    return """
        {"description": "Bland diet", "instruction": "Boiled chicken and rice, 3 times a day",
         "startDate": "%s", "endDate": %s}"""
        .formatted(start, end == null ? "null" : "\"" + end + "\"");
  }

  @Test
  @DisplayName("The vet registers a treatment and it comes back ACTIVE in the consultation")
  void registerTreatment() throws Exception {
    var id = consultation(true);
    var today = LocalDate.now();

    var reply = api.send(HttpMethod.POST, BASE + "/" + id + "/treatments", vet(),
        treatmentBody(today, today.plusDays(7)));

    assertThat(reply.status()).as(reply.body()).isEqualTo(201);
    assertThat(reply.body()).contains("\"treatments\":[{", "Bland diet", "\"status\":\"ACTIVE\"",
        "\"prescribedByVeterinarianId\":" + clinic.veterinarianId());
  }

  @Test
  @DisplayName("A treatment without end date is allowed")
  void treatmentWithoutEnd() throws Exception {
    var id = consultation(true);

    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/treatments", vet(),
        treatmentBody(LocalDate.now(), null)).status()).isEqualTo(201);
  }

  @Test
  @DisplayName("A treatment that ends before it starts is rejected")
  void treatmentEndsBeforeStart() throws Exception {
    var id = consultation(true);
    var today = LocalDate.now();

    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/treatments", vet(),
        treatmentBody(today, today.minusDays(1))).status()).isEqualTo(400);
  }

  @Test
  @DisplayName("The vet issues a prescription with two medications")
  void issuePrescription() throws Exception {
    var id = consultation(true);

    var reply = api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions", vet(),
        PRESCRIPTION_BODY);

    assertThat(reply.status()).as(reply.body()).isEqualTo(201);
    assertThat(reply.body()).contains("\"prescriptions\":[{", "Metronidazole 250 mg",
        "Omeprazole 10 mg", "Give with food", "\"issuedAt\":\"");
  }

  @Test
  @DisplayName("A prescription without medications is rejected with 400, not 500")
  void prescriptionWithoutMedications() throws Exception {
    var id = consultation(true);

    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions", vet(),
        "{\"generalInstruction\": \"x\"}").status()).isEqualTo(400);
    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions", vet(),
        "{\"medications\": []}").status()).isEqualTo(400);
    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions", vet(),
        "{\"medications\": [{\"name\": \"X\"}]}").status()).isEqualTo(400);
  }

  @Test
  @DisplayName("Treatments and prescriptions need the consultation IN_PROGRESS")
  void needsInProgress() throws Exception {
    var id = consultation(false);

    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/treatments", vet(),
        treatmentBody(LocalDate.now(), null)).status()).isEqualTo(409);
    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions", vet(),
        PRESCRIPTION_BODY).status()).isEqualTo(409);
  }

  @Test
  @DisplayName("Only the veterinarian in charge can prescribe; the owner cannot")
  void onlyVetInCharge() throws Exception {
    var id = consultation(true);
    var otherClinic = api.clinicWithVeterinarian();

    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions",
        otherClinic.holder().token(), PRESCRIPTION_BODY).status()).isEqualTo(403);
    assertThat(api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions",
        owner.owner().token(), PRESCRIPTION_BODY).status()).isEqualTo(403);
  }

  @Test
  @DisplayName("The owner sees the prescription in the pet history")
  void ownerSeesPrescription() throws Exception {
    var id = consultation(true);
    api.send(HttpMethod.POST, BASE + "/" + id + "/prescriptions", vet(), PRESCRIPTION_BODY);

    var history = api.send(HttpMethod.GET,
        "/api/v1/pets/" + owner.petId() + "/clinical-consultations", owner.owner().token(), null);

    assertThat(history.status()).as(history.body()).isEqualTo(200);
    assertThat(history.body()).contains("Metronidazole 250 mg");
  }

  // ------------------------------------------------ status of a treatment (2.2.0)

  private long treatmentId(long consultationId) throws Exception {
    var reply = api.send(HttpMethod.POST, BASE + "/" + consultationId + "/treatments", vet(),
        treatmentBody(LocalDate.now(), null));
    assertThat(reply.status()).as(reply.body()).isEqualTo(201);
    return Long.parseLong(PetCareApiClient.extract(reply.body(), "\"treatments\":\\[\\{\"id\":(\\d+)"));
  }

  private String treatmentUrl(long consultationId, long treatmentId, String action) {
    return BASE + "/" + consultationId + "/treatments/" + treatmentId + "/" + action;
  }

  @Test
  @DisplayName("The vet completes a treatment: 200 with status, reason and who changed it")
  void completeTreatment() throws Exception {
    var id = consultation(true);
    var treatmentId = treatmentId(id);

    var reply = api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "complete"), vet(),
        "{\"reason\": \"Healed\"}");

    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).contains("\"status\":\"COMPLETED\"", "\"statusReason\":\"Healed\"",
        "\"statusChangedByVeterinarianId\":" + clinic.veterinarianId(), "\"statusChangedAt\":\"");
  }

  @Test
  @DisplayName("Complete works without body; a second change is 409")
  void completeWithoutBodyThenConflict() throws Exception {
    var id = consultation(true);
    var treatmentId = treatmentId(id);

    assertThat(api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "complete"), vet(), null)
        .status()).isEqualTo(200);
    assertThat(api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "suspend"), vet(),
        "{\"reason\": \"Too late\"}").status()).isEqualTo(409);
  }

  @Test
  @DisplayName("Suspend needs a reason (400) and then shows SUSPENDED")
  void suspendTreatment() throws Exception {
    var id = consultation(true);
    var treatmentId = treatmentId(id);

    assertThat(api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "suspend"), vet(), null)
        .status()).isEqualTo(400);
    assertThat(api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "suspend"), vet(),
        "{\"reason\": \" \"}").status()).isEqualTo(400);
    var reply = api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "suspend"), vet(),
        "{\"reason\": \"Allergic reaction\"}");
    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body()).contains("\"status\":\"SUSPENDED\"", "Allergic reaction");
  }

  @Test
  @DisplayName("Another vet of the same clinic can close the treatment; other clinics and owners cannot")
  void whoCanChangeTreatment() throws Exception {
    var id = consultation(true);
    var treatmentId = treatmentId(id);
    var otherClinic = api.clinicWithVeterinarian();
    var colleague = api.addVeterinarian(clinic);

    assertThat(api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "complete"),
        otherClinic.holder().token(), null).status()).isEqualTo(403);
    assertThat(api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "complete"),
        owner.owner().token(), null).status()).isEqualTo(403);
    var reply = api.send(HttpMethod.PUT, treatmentUrl(id, treatmentId, "complete"),
        colleague.member().token(), null);
    assertThat(reply.status()).as(reply.body()).isEqualTo(200);
    assertThat(reply.body())
        .contains("\"statusChangedByVeterinarianId\":" + colleague.veterinarianId());
  }

  @Test
  @DisplayName("Unknown treatment or consultation is 404")
  void unknownTreatment() throws Exception {
    var id = consultation(true);

    assertThat(api.send(HttpMethod.PUT, treatmentUrl(id, 999_999, "complete"), vet(), null)
        .status()).isEqualTo(404);
    assertThat(api.send(HttpMethod.PUT, treatmentUrl(999_999, 1, "complete"), vet(), null)
        .status()).isEqualTo(404);
  }
}
