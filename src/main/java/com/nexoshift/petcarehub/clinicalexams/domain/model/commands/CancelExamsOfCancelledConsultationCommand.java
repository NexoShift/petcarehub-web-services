package com.nexoshift.petcarehub.clinicalexams.domain.model.commands;

/**
 * Sent by the system, not by a user: the consultation was cancelled, so the exams that are still
 * pending in it are cancelled too.
 */
public record CancelExamsOfCancelledConsultationCommand(Long consultationId, String reason) {

    public CancelExamsOfCancelledConsultationCommand {
        if (consultationId == null || consultationId <= 0) {
            throw new IllegalArgumentException("Consultation id must be greater than zero");
        }
    }
}
