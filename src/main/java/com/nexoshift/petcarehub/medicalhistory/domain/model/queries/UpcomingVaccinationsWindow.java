package com.nexoshift.petcarehub.medicalhistory.domain.model.queries;

/** How far ahead the upcoming vaccinations can look: 1 to 365 days (default 30). */
public final class UpcomingVaccinationsWindow {

  public static final int DEFAULT_DAYS = 30;
  public static final int MAX_DAYS = 365;

  private UpcomingVaccinationsWindow() {
  }

  static void validate(int days) {
    if (days < 1 || days > MAX_DAYS) {
      throw new IllegalArgumentException("Days must be between 1 and " + MAX_DAYS);
    }
  }
}
