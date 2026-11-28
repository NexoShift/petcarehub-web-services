package com.nexoshift.petcarehub.clinicalexams.domain.model.commands;

import com.nexoshift.petcarehub.clinicalexams.domain.model.valueobjects.ExamType;

public record RequestClinicalExamCommand(
        Long consultationId, Long requesterUserId, ExamType type, String indication) {

    /** Same length as the indication column. */
    public static final int MAX_INDICATION = 500;

    public RequestClinicalExamCommand {
        if (consultationId == null || consultationId <= 0) {
            throw new IllegalArgumentException("Consultation id must be greater than zero");
        }
        if (type == null) {
            throw new IllegalArgumentException("Exam type is required");
        }
        if (indication == null || indication.isBlank()) {
            throw new IllegalArgumentException(
                    "Exam indication is required: write why the exam is requested");
        }
        indication = indication.trim();
        if (indication.length() > MAX_INDICATION) {
            throw new IllegalArgumentException(
                    "Exam indication cannot be longer than " + MAX_INDICATION + " characters");
        }
    }
}