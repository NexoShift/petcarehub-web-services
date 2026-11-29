package com.nexoshift.petcarehub.clinicalexams.application.internal.eventhandlers;

import com.nexoshift.petcarehub.clinicalattention.interfaces.acl.events.ClinicalConsultationCancelledIntegrationEvent;
import com.nexoshift.petcarehub.clinicalexams.domain.model.commands.CancelExamsOfCancelledConsultationCommand;
import com.nexoshift.petcarehub.clinicalexams.domain.services.ClinicalExamCommandService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * When a consultation is cancelled, its exams that were only REQUESTED are cancelled too, so no
 * exam stays waiting forever in the worklist of the clinic. Exams IN_PROCESS keep going.
 */
@Service("clinicalExamsConsultationCancelledEventHandler")
public class ClinicalConsultationCancelledEventHandler {

    private final ClinicalExamCommandService commandService;

    public ClinicalConsultationCancelledEventHandler(ClinicalExamCommandService commandService) {
        this.commandService = commandService;
    }

    @EventListener
    public void on(ClinicalConsultationCancelledIntegrationEvent event) {
        commandService.handle(new CancelExamsOfCancelledConsultationCommand(
                event.consultationId(), event.reason()));
    }
}
