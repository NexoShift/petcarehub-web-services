package com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ClinicalReportDataSoapTest {

  @Test
  void readsTheFourLabelledSections() {
    var soap = ClinicalReportData.Soap.parse("""
        S: prurito de 7 días
        O: eritema
        en ambos oídos
        a: otitis externa
        P - citología""");

    assertThat(soap.isStructured()).isTrue();
    assertThat(soap.subjective()).isEqualTo("prurito de 7 días");
    assertThat(soap.objective()).isEqualTo("eritema\nen ambos oídos");
    assertThat(soap.assessment()).isEqualTo("otitis externa");
    assertThat(soap.plan()).isEqualTo("citología");
  }

  @Test
  void aTextWithoutAllTheLabelsIsKeptAsFreeText() {
    var missingPlan = ClinicalReportData.Soap.parse("S: a\nO: b\nA: c");
    var noLabels = ClinicalReportData.Soap.parse("Paciente estable, control en 10 días.");
    var repeated = ClinicalReportData.Soap.parse("S: a\nS: b\nO: c\nA: d\nP: e");

    assertThat(missingPlan.isStructured()).isFalse();
    assertThat(missingPlan.freeText()).isEqualTo("S: a\nO: b\nA: c");
    assertThat(noLabels.freeText()).isEqualTo("Paciente estable, control en 10 días.");
    assertThat(repeated.isStructured()).isFalse();
  }
}
