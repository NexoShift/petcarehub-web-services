package com.nexoshift.petcarehub.clinicalattention.domain.exceptions;

import com.nexoshift.petcarehub.shared.domain.exceptions.NotFoundException;

public class TreatmentNotFoundException extends NotFoundException {

  public TreatmentNotFoundException(Long consultationId, Long treatmentId) {
    super("Treatment with id " + treatmentId + " was not found in clinical consultation "
            + consultationId);
  }
}
