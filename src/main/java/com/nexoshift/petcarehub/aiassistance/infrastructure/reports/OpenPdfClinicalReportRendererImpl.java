package com.nexoshift.petcarehub.aiassistance.infrastructure.reports;

import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports.ClinicalReportData;
import com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports.ClinicalReportRenderer;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Confirmed SOAP report as an A4 PDF, with OpenPDF 2.0.x.
 * <pre>
 *   header   : PetCare Hub band + clinic (name, RUC, address, phone)
 *   summary  : consultation number, date and veterinarian
 *   patient  : patient and owner side by side
 *   body     : reason, the four SOAP blocks (or the edited free text) and the AI alerts
 *   signature: line, veterinarian name, CMVP and specialty
 *   footer   : AI note and page number on every page
 * </pre>
 * Colours follow the web: navy #032B59 and turquoise #0BC3BD.
 */
@Service
public class OpenPdfClinicalReportRendererImpl implements ClinicalReportRenderer {

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final String MISSING = "No registrado";

  private static final Color NAVY = new Color(0x03, 0x2B, 0x59);
  private static final Color TURQUOISE = new Color(0x0B, 0xC3, 0xBD);
  private static final Color LIGHT = new Color(0xEE, 0xF6, 0xF8);
  private static final Color GREY = new Color(0x5F, 0x6B, 0x7A);
  private static final Color LINE = new Color(0xD5, 0xDD, 0xE5);
  private static final Color ALERT_BG = new Color(0xFF, 0xF6, 0xE5);
  private static final Color ALERT = new Color(0xB2, 0x6A, 0x00);

  private static final Font BRAND = new Font(Font.HELVETICA, 9, Font.BOLD, TURQUOISE);
  private static final Font TITLE = new Font(Font.HELVETICA, 18, Font.BOLD, Color.WHITE);
  private static final Font CLINIC = new Font(Font.HELVETICA, 12, Font.BOLD, Color.WHITE);
  private static final Font CLINIC_DATA = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, Color.WHITE);
  private static final Font LABEL = new Font(Font.HELVETICA, 7.5f, Font.BOLD, GREY);
  private static final Font VALUE = new Font(Font.HELVETICA, 10, Font.NORMAL, Color.BLACK);
  private static final Font VALUE_BOLD = new Font(Font.HELVETICA, 10, Font.BOLD, NAVY);
  private static final Font SECTION = new Font(Font.HELVETICA, 10, Font.BOLD, NAVY);
  private static final Font LETTER = new Font(Font.HELVETICA, 16, Font.BOLD, Color.WHITE);
  private static final Font BODY = new Font(Font.HELVETICA, 10, Font.NORMAL, Color.BLACK);
  private static final Font ALERT_TITLE = new Font(Font.HELVETICA, 9.5f, Font.BOLD, ALERT);
  private static final Font ALERT_TEXT = new Font(Font.HELVETICA, 9, Font.NORMAL, Color.BLACK);
  private static final Font SIGNATURE = new Font(Font.HELVETICA, 10, Font.BOLD, NAVY);
  private static final Font SMALL = new Font(Font.HELVETICA, 8, Font.NORMAL, GREY);
  private static final Font NOTE = new Font(Font.HELVETICA, 7.5f, Font.ITALIC, GREY);

  @Override
  public byte[] render(ClinicalReportData data) {
    var out = new ByteArrayOutputStream();
    var document = new Document(PageSize.A4, 40, 40, 36, 60);
    var writer = PdfWriter.getInstance(document, out);
    writer.setPageEvent(new Footer(aiNote(data)));
    document.addTitle("Informe clínico - Consulta " + data.consultationId());
    document.addAuthor(data.veterinarian().fullName());
    document.addCreator("PetCare Hub");
    document.open();
    document.add(header(data.clinic()));
    document.add(summary(data));
    document.add(patientAndOwner(data));
    document.add(sectionTitle("MOTIVO DE CONSULTA"));
    document.add(boxed(text(data.reason())));
    document.add(sectionTitle("NOTA CLÍNICA SOAP"));
    document.add(soap(data.soap()));
    if (!data.warnings().isEmpty()) {
      document.add(alerts(data.warnings()));
    }
    document.add(signature(data.veterinarian()));
    document.close();
    return out.toByteArray();
  }

  // ------------------------------------------------------------------ blocks

  private static PdfPTable header(ClinicalReportData.Clinic clinic) {
    var table = table(new float[] {1.1f, 1f});
    var left = cell(NAVY, 14);
    left.addElement(new Paragraph("PETCARE HUB", BRAND));
    var title = new Paragraph("Informe clínico", TITLE);
    title.setSpacingBefore(2);
    left.addElement(title);
    table.addCell(left);

    var right = cell(NAVY, 14);
    right.setHorizontalAlignment(Element.ALIGN_RIGHT);
    var name = new Paragraph(clinic.name(), CLINIC);
    name.setAlignment(Element.ALIGN_RIGHT);
    right.addElement(name);
    for (var line : clinicLines(clinic)) {
      var paragraph = new Paragraph(line, CLINIC_DATA);
      paragraph.setAlignment(Element.ALIGN_RIGHT);
      right.addElement(paragraph);
    }
    table.addCell(right);

    var accent = new PdfPCell();
    accent.setColspan(2);
    accent.setFixedHeight(4);
    accent.setBorder(Rectangle.NO_BORDER);
    accent.setBackgroundColor(TURQUOISE);
    table.addCell(accent);
    return table;
  }

  private static List<String> clinicLines(ClinicalReportData.Clinic clinic) {
    var lines = new ArrayList<String>();
    if (present(clinic.ruc())) {
      lines.add("RUC " + clinic.ruc());
    }
    if (present(clinic.address())) {
      lines.add(clinic.address());
    }
    if (present(clinic.phone())) {
      lines.add("Tel. " + clinic.phone());
    }
    return lines;
  }

  private static PdfPTable summary(ClinicalReportData data) {
    var table = table(new float[] {1f, 1f, 2f});
    table.setSpacingBefore(12);
    table.addCell(field("CONSULTA N.º", String.valueOf(data.consultationId()), LIGHT));
    table.addCell(field("FECHA", DATE.format(data.date()), LIGHT));
    table.addCell(field("MÉDICO VETERINARIO", data.veterinarian().fullName(), LIGHT));
    return table;
  }

  private static PdfPTable patientAndOwner(ClinicalReportData data) {
    var patient = data.patient();
    var owner = data.owner();
    var table = table(new float[] {1f, 1f});
    table.setSpacingBefore(10);
    table.addCell(columnTitle("PACIENTE"));
    table.addCell(columnTitle("PROPIETARIO"));
    table.addCell(pairs(
        "Nombre", patient.name(),
        "Especie", patient.species(),
        "Raza", patient.breed(),
        "Sexo", patient.sex(),
        "Edad", patient.age()));
    table.addCell(pairs(
        "Nombre", owner.fullName(),
        "Teléfono", owner.phone(),
        "Correo", owner.email()));
    return table;
  }

  private static PdfPTable soap(ClinicalReportData.Soap soap) {
    if (!soap.isStructured()) {
      return boxed(text(soap.freeText()));
    }
    var table = table(new float[] {0.09f, 0.91f});
    soapRow(table, "S", "Subjetivo", soap.subjective());
    soapRow(table, "O", "Objetivo", soap.objective());
    soapRow(table, "A", "Evaluación", soap.assessment());
    soapRow(table, "P", "Plan", soap.plan());
    return table;
  }

  private static void soapRow(PdfPTable table, String letter, String title, String body) {
    var letterCell = new PdfPCell(new Phrase(letter, LETTER));
    letterCell.setBackgroundColor(NAVY);
    letterCell.setBorder(Rectangle.NO_BORDER);
    letterCell.setHorizontalAlignment(Element.ALIGN_CENTER);
    letterCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
    letterCell.setPaddingBottom(6);
    table.addCell(letterCell);

    var content = new PdfPCell();
    content.setBorder(Rectangle.BOTTOM | Rectangle.RIGHT | Rectangle.TOP);
    content.setBorderColor(LINE);
    content.setPadding(8);
    content.addElement(new Paragraph(title.toUpperCase(), LABEL));
    var paragraph = text(body);
    paragraph.setSpacingBefore(2);
    content.addElement(paragraph);
    table.addCell(content);

    var gap = new PdfPCell();
    gap.setColspan(2);
    gap.setFixedHeight(5);
    gap.setBorder(Rectangle.NO_BORDER);
    table.addCell(gap);
  }

  private static PdfPTable alerts(List<String> warnings) {
    var table = table(new float[] {1f});
    table.setSpacingBefore(4);
    var cell = new PdfPCell();
    cell.setBackgroundColor(ALERT_BG);
    cell.setBorder(Rectangle.LEFT);
    cell.setBorderColorLeft(ALERT);
    cell.setBorderWidthLeft(3);
    cell.setPadding(9);
    cell.addElement(new Paragraph("Alertas a revisar", ALERT_TITLE));
    for (var warning : warnings) {
      var item = new Paragraph("•  " + warning, ALERT_TEXT);
      item.setIndentationLeft(4);
      item.setSpacingBefore(2);
      cell.addElement(item);
    }
    table.addCell(cell);
    return table;
  }

  private static PdfPTable signature(ClinicalReportData.Veterinarian veterinarian) {
    var table = table(new float[] {1f, 1f});
    table.setSpacingBefore(46);
    table.setKeepTogether(true);
    var empty = new PdfPCell();
    empty.setBorder(Rectangle.NO_BORDER);
    table.addCell(empty);

    var cell = new PdfPCell();
    cell.setBorder(Rectangle.TOP);
    cell.setBorderColor(NAVY);
    cell.setPaddingTop(5);
    cell.addElement(centered(veterinarian.fullName(), SIGNATURE));
    cell.addElement(centered("CMVP N.º " + orMissing(veterinarian.licenseNumber()), SMALL));
    if (present(veterinarian.specialty())) {
      cell.addElement(centered(veterinarian.specialty(), SMALL));
    }
    cell.addElement(centered("Médico veterinario responsable", SMALL));
    table.addCell(cell);
    return table;
  }

  // ------------------------------------------------------------------ helpers

  private static String aiNote(ClinicalReportData data) {
    return (data.edited()
        ? "Borrador generado con IA (" + data.model() + ") y editado por el médico veterinario."
        : "Borrador generado con IA (" + data.model() + ") y aceptado por el médico veterinario.");
  }

  private static PdfPTable table(float[] widths) {
    var table = new PdfPTable(widths);
    table.setWidthPercentage(100);
    return table;
  }

  private static PdfPCell cell(Color background, float padding) {
    var cell = new PdfPCell();
    cell.setBackgroundColor(background);
    cell.setBorder(Rectangle.NO_BORDER);
    cell.setPadding(padding);
    return cell;
  }

  private static PdfPCell field(String label, String value, Color background) {
    var cell = cell(background, 8);
    cell.setBorder(Rectangle.LEFT);
    cell.setBorderColorLeft(TURQUOISE);
    cell.setBorderWidthLeft(2);
    cell.addElement(new Paragraph(label, LABEL));
    cell.addElement(new Paragraph(orMissing(value), VALUE_BOLD));
    return cell;
  }

  private static PdfPCell columnTitle(String title) {
    var cell = new PdfPCell(new Phrase(title, SECTION));
    cell.setBorder(Rectangle.BOTTOM);
    cell.setBorderColorBottom(TURQUOISE);
    cell.setBorderWidthBottom(1.5f);
    cell.setPaddingBottom(4);
    cell.setPaddingRight(12);
    return cell;
  }

  /** Label/value rows: "Nombre", "Rocky", "Especie", "Perro", ... */
  private static PdfPCell pairs(String... labelsAndValues) {
    var inner = table(new float[] {0.32f, 0.68f});
    for (int i = 0; i < labelsAndValues.length; i += 2) {
      var label = new PdfPCell(new Phrase(labelsAndValues[i], SMALL));
      label.setBorder(Rectangle.NO_BORDER);
      label.setPaddingTop(4);
      inner.addCell(label);
      var value = new PdfPCell(new Phrase(orMissing(labelsAndValues[i + 1]), VALUE));
      value.setBorder(Rectangle.NO_BORDER);
      value.setPaddingTop(3);
      inner.addCell(value);
    }
    var cell = new PdfPCell(inner);
    cell.setBorder(Rectangle.NO_BORDER);
    cell.setPaddingTop(4);
    cell.setPaddingRight(12);
    return cell;
  }

  private static Paragraph sectionTitle(String title) {
    var paragraph = new Paragraph();
    paragraph.setSpacingBefore(14);
    paragraph.setSpacingAfter(5);
    paragraph.add(new Chunk(title, SECTION));
    return paragraph;
  }

  private static PdfPTable boxed(Paragraph paragraph) {
    var table = table(new float[] {1f});
    var cell = new PdfPCell();
    cell.setBorderColor(LINE);
    cell.setPadding(9);
    cell.addElement(paragraph);
    table.addCell(cell);
    return table;
  }

  private static Paragraph text(String value) {
    var paragraph = new Paragraph(present(value) ? value : MISSING, BODY);
    paragraph.setLeading(14);
    return paragraph;
  }

  private static Paragraph centered(String value, Font font) {
    var paragraph = new Paragraph(value, font);
    paragraph.setAlignment(Element.ALIGN_CENTER);
    return paragraph;
  }

  private static boolean present(String value) {
    return value != null && !value.isBlank();
  }

  private static String orMissing(String value) {
    return present(value) ? value : MISSING;
  }

  /** AI note and page number at the bottom of every page. */
  private static final class Footer extends PdfPageEventHelper {

    private final String note;

    private Footer(String note) {
      this.note = note;
    }

    @Override
    public void onEndPage(PdfWriter writer, Document document) {
      var canvas = writer.getDirectContent();
      canvas.saveState();
      canvas.setColorStroke(LINE);
      canvas.setLineWidth(0.5f);
      canvas.moveTo(document.left(), 44);
      canvas.lineTo(document.right(), 44);
      canvas.stroke();
      canvas.restoreState();
      ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT, new Phrase(note, NOTE),
          document.left(), 32, 0);
      ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT,
          new Phrase("La decisión clínica es responsabilidad del veterinario. "
              + "Generado con PetCare Hub.", NOTE), document.left(), 22, 0);
      ColumnText.showTextAligned(canvas, Element.ALIGN_RIGHT,
          new Phrase("Página " + writer.getPageNumber(), NOTE), document.right(), 22, 0);
    }
  }
}
