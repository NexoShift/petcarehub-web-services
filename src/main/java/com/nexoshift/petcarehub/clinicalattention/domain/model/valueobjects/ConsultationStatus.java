package com.nexoshift.petcarehub.clinicalattention.domain.model.valueobjects;

import java.util.List;

/** Life cycle of a clinical consultation. */
public enum ConsultationStatus {
  CREATED,
  IN_PROGRESS,
  COMPLETED,
  CANCELLED;

  /** A consultation can be cancelled until it is completed. */
  public boolean allowsCancellation() {
    return isOpen();
  }

  /** CREATED or IN_PROGRESS: the attention has not finished yet. */
  public boolean isOpen() {
    return this == CREATED || this == IN_PROGRESS;
  }

  /** The statuses for which {@link #isOpen()} is true. */
  public static List<ConsultationStatus> openStatuses() {
    return List.of(CREATED, IN_PROGRESS);
  }
}
