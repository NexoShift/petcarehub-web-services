package com.nexoshift.petcarehub.clinicalattention.application.internal.eventhandlers;

import com.nexoshift.petcarehub.clinicalattention.domain.model.events.ClinicalConsultationCancelledEvent;
import com.nexoshift.petcarehub.clinicalattention.interfaces.acl.events.ClinicalConsultationCancelledIntegrationEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/**
 * Re-publishes the internal domain event as the integration event that other bounded contexts
 * (Clinical Exams) can listen to without importing Clinical Attention internals.
 */
@Service
public class ClinicalConsultationCancelledEventHandler {

  private final ApplicationEventPublisher eventPublisher;

  public ClinicalConsultationCancelledEventHandler(ApplicationEventPublisher eventPublisher) {
    this.eventPublisher = eventPublisher;
  }

  @EventListener
  public void on(ClinicalConsultationCancelledEvent event) {
    eventPublisher.publishEvent(new ClinicalConsultationCancelledIntegrationEvent(
            event.consultationId(), event.petId(), event.clinicId(), event.reason(),
            event.cancelledAt()));
  }
}
