package com.nexoshift.petcarehub.profiles.domain;

import com.nexoshift.petcarehub.profiles.domain.exceptions.ClinicPatientDischargedException;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.ClinicPatient;
import com.nexoshift.petcarehub.profiles.domain.model.commands.CreateClinicPatientCommand;
import com.nexoshift.petcarehub.profiles.domain.model.commands.DischargeClinicPatientCommand;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClinicPatientTest {

  private static ClinicPatient patient() {
    return new ClinicPatient(new CreateClinicPatientCommand(3L, 5L, "PET-ABC"));
  }

  @Test
  @DisplayName("A new patient is active")
  void startsActive() {
    var patient = patient();

    assertThat(patient.isActive()).isTrue();
    assertThat(patient.getDischargedAt()).isNull();
  }

  @Test
  @DisplayName("Discharge keeps when and the trimmed reason")
  void discharge() {
    var patient = patient();
    var before = Instant.now();

    patient.discharge("  Moved away ");

    assertThat(patient.isActive()).isFalse();
    assertThat(patient.getDischargedAt()).isBetween(before, Instant.now());
    assertThat(patient.getDischargeReason()).isEqualTo("Moved away");
  }

  @Test
  @DisplayName("A blank reason is stored as null; discharging twice is 409")
  void dischargeTwice() {
    var patient = patient();
    patient.discharge(" ");

    assertThat(patient.getDischargeReason()).isNull();
    assertThatThrownBy(() -> patient.discharge(null))
        .isInstanceOf(ClinicPatientDischargedException.class);
  }

  @Test
  @DisplayName("Readmit makes the patient active again and clears the discharge")
  void readmit() {
    var patient = patient();
    patient.discharge("Moved away");

    patient.readmit();

    assertThat(patient.isActive()).isTrue();
    assertThat(patient.getDischargeReason()).isNull();
  }

  @Test
  @DisplayName("The command checks ids and the reason length")
  void command() {
    assertThatThrownBy(() -> new DischargeClinicPatientCommand(0L, 5L, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new DischargeClinicPatientCommand(3L, null, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new DischargeClinicPatientCommand(3L, 5L, "x".repeat(501)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> patient().discharge("x".repeat(501)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
