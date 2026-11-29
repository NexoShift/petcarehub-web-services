package com.nexoshift.petcarehub.aiassistance.infrastructure.reports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports.ClinicalReportData;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class OpenPdfClinicalReportRendererImplTest {

  private final OpenPdfClinicalReportRendererImpl renderer = new OpenPdfClinicalReportRendererImpl();

  static ClinicalReportData sample(ClinicalReportData.Soap soap, boolean edited) {
    return new ClinicalReportData(4L, LocalDate.of(2026, 11, 27),
        new ClinicalReportData.Clinic("Clínica Veterinaria San Martín", "20601234567",
            "Av. Primavera 1234, Santiago de Surco, Lima", "01 345 6789"),
        new ClinicalReportData.Veterinarian("Lucía Ramírez Torres", "12345", "Dermatología"),
        new ClinicalReportData.Patient("Rocky", "Perro", "Bulldog francés", "Macho",
            "3 años y 2 meses"),
        new ClinicalReportData.Owner("Carlos Mendoza Ruiz", "987 654 321",
            "carlos.mendoza@example.com"),
        "Rascado intenso en orejas desde hace una semana", soap,
        List.of("Descartar otitis externa bacteriana con citología antes de iniciar el tratamiento.",
            "Confirmar el peso actual para ajustar la dosis."),
        edited, "gpt-5.4-mini");
  }

  private static String text(byte[] pdf) throws Exception {
    var reader = new PdfReader(pdf);
    var extractor = new PdfTextExtractor(reader);
    var text = new StringBuilder();
    for (int page = 1; page <= reader.getNumberOfPages(); page++) {
      text.append(extractor.getTextFromPage(page)).append('\n');
    }
    return text.toString();
  }

  @Test
  void rendersTheClinicTheVeterinarianTheOwnerAndTheSoapSections() throws Exception {
    var pdf = renderer.render(sample(ClinicalReportData.Soap.of(
        "Prurito ótico bilateral de 7 días; sacude la cabeza.",
        "Eritema y cerumen oscuro en ambos conductos; sin dolor a la palpación.",
        "Otitis externa, probable origen atópico.",
        "Citología ótica, limpieza con solución ceruminolítica y control en 10 días."), false));

    assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
    var text = text(pdf);
    assertTrue(text.contains("Clínica Veterinaria San Martín"), text);
    assertTrue(text.contains("RUC 20601234567"), text);
    assertTrue(text.contains("Lucía Ramírez Torres"), text);
    assertTrue(text.contains("CMVP N.º 12345"), text);
    assertTrue(text.contains("Carlos Mendoza Ruiz"), text);
    assertTrue(text.contains("Rocky"), text);
    assertTrue(text.contains("EVALUACIÓN"), text);
    assertTrue(text.contains("Alertas a revisar"), text);
    assertTrue(text.contains("aceptado por el médico veterinario"), text);
    assertTrue(text.contains("Página 1"), text);

    // Sample for review: target/reports/informe-clinico-muestra.pdf
    var sampleFile = Path.of("target", "reports", "informe-clinico-muestra.pdf");
    Files.createDirectories(sampleFile.getParent());
    Files.write(sampleFile, pdf);
  }

  @Test
  void anEditedNoteWithoutLabelsIsPrintedAsItIs() throws Exception {
    var pdf = renderer.render(sample(
        ClinicalReportData.Soap.parse("Paciente estable. Se indica control en 10 días."), true));

    var text = text(pdf);
    assertTrue(text.contains("Paciente estable."), text);
    assertTrue(text.contains("editado por el médico veterinario"), text);
  }

  @Test
  void missingProfileDataSaysNotRegistered() throws Exception {
    var data = new ClinicalReportData(5L, LocalDate.of(2026, 11, 27),
        new ClinicalReportData.Clinic("Clínica veterinaria", null, null, null),
        new ClinicalReportData.Veterinarian("Médico veterinario", null, null),
        new ClinicalReportData.Patient("Paciente 9", "No registrado", "No registrado",
            "No registrado", "No registrado"),
        new ClinicalReportData.Owner("No registrado", null, null),
        "Control", ClinicalReportData.Soap.of("s", "o", "a", "p"), null, false, "gpt-5.4-mini");

    var text = text(renderer.render(data));
    assertTrue(text.contains("CMVP N.º No registrado"), text);
    assertTrue(!text.contains("Alertas a revisar"), text);
  }
}
