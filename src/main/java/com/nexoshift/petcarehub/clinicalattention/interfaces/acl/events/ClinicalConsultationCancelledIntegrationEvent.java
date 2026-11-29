package com.nexoshift.petcarehub.clinicalattention.interfaces.acl.events;

import java.time.Instant;

/**
 * Published contract: a consultation was cancelled before it was completed. Clinical Exams listens
 * to it to cancel the exams that were still pending. It only carries simple types.
 */
public record ClinicalConsultationCancelledIntegrationEvent(
        Long consultationId, Long petId, Long clinicId, String reason, Instant cancelledAt) {
}
