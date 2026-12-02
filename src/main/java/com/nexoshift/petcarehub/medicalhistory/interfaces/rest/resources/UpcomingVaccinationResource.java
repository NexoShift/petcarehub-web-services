package com.nexoshift.petcarehub.medicalhistory.interfaces.rest.resources;

import java.time.LocalDate;

/**
 * A booster due soon. {@code overdue} is true when {@code nextDoseOn} already passed, and then
 * {@code daysUntilDue} is negative.
 */
public record UpcomingVaccinationResource(Long petId, Long vaccinationId, String vaccineName,
                                          Integer doseNumber, LocalDate appliedOn,
                                          LocalDate nextDoseOn, Long clinicId, boolean overdue,
                                          long daysUntilDue) {
}
