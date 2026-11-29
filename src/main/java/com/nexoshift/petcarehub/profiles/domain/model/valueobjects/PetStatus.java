package com.nexoshift.petcarehub.profiles.domain.model.valueobjects;

/**
 * ACTIVE: the pet is attended and counts for the plan limit.
 * ARCHIVED: the pet died, was given away or the owner no longer uses it. Its history is kept and
 * can be read, but it does not count for the plan and no new consultation can be opened for it.
 */
public enum PetStatus {
    ACTIVE,
    ARCHIVED
}
