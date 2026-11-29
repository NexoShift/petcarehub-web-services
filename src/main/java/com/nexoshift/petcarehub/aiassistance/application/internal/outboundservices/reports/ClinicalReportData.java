package com.nexoshift.petcarehub.aiassistance.application.internal.outboundservices.reports;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What the confirmed clinical report shows: who issues it (clinic and veterinarian), for whom
 * (patient and owner), the reason, the SOAP note confirmed by the vet and the AI alerts.
 * Every text is already readable: the renderer only lays it out.
 */
public record ClinicalReportData(Long consultationId, LocalDate date, Clinic clinic,
    Veterinarian veterinarian, Patient patient, Owner owner, String reason, Soap soap,
    List<String> warnings, boolean edited, String model) {

  public ClinicalReportData {
    warnings = warnings == null ? List.of() : List.copyOf(warnings);
  }

  /** Clinic that issues the report. */
  public record Clinic(String name, String ruc, String address, String phone) {
  }

  /** Veterinarian who confirmed the note and signs the report. */
  public record Veterinarian(String fullName, String licenseNumber, String specialty) {
  }

  /** Patient data shown in the report. The pet code is not printed. */
  public record Patient(String name, String species, String breed, String sex, String age) {
  }

  /** Owner contact data: only for the printed report, never for the LLM. */
  public record Owner(String fullName, String phone, String email) {
  }

  /**
   * SOAP note. When the vet edited the text and it no longer has the "S:/O:/A:/P:" labels,
   * the whole text goes in {@code freeText} and the sections are null.
   */
  public record Soap(String subjective, String objective, String assessment, String plan,
      String freeText) {

    private static final Pattern LABEL =
        Pattern.compile("^\\s*([SOAP])\\s*[:.\\-]\\s*(.*)$", Pattern.CASE_INSENSITIVE);

    public static Soap of(String subjective, String objective, String assessment, String plan) {
      return new Soap(subjective, objective, assessment, plan, null);
    }

    public boolean isStructured() {
      return freeText == null;
    }

    /**
     * Reads a text like "S: ...\nO: ...\nA: ...\nP: ..." (the format of an accepted draft and
     * the usual format of an edited one). Lines without a label continue the previous section.
     * If any of the four labels is missing, the text is kept as it is in {@code freeText}.
     */
    public static Soap parse(String text) {
      if (text == null || text.isBlank()) {
        return new Soap(null, null, null, null, "");
      }
      var sections = new StringBuilder[4];
      int current = -1;
      for (var line : text.strip().split("\\R")) {
        var matcher = LABEL.matcher(line);
        if (matcher.matches()) {
          current = "SOAP".indexOf(matcher.group(1).toUpperCase(Locale.ROOT));
          if (sections[current] != null) {
            return new Soap(null, null, null, null, text.strip());
          }
          sections[current] = new StringBuilder(matcher.group(2).strip());
        } else if (current >= 0) {
          sections[current].append('\n').append(line.strip());
        } else if (!line.isBlank()) {
          return new Soap(null, null, null, null, text.strip());
        }
      }
      for (var section : sections) {
        if (section == null) {
          return new Soap(null, null, null, null, text.strip());
        }
      }
      return of(sections[0].toString().strip(), sections[1].toString().strip(),
          sections[2].toString().strip(), sections[3].toString().strip());
    }
  }
}
