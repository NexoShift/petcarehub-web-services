package com.nexoshift.petcarehub.iam.application.internal.outboundservices.acl;

/** What IAM needs from Profiles &amp; Organization. */
public interface ExternalProfilesService {

  /**
   * Before an inactive member is activated again: if the user is a veterinarian of a clinic,
   * the clinic plan must have a free seat. Throws 403 / 409 otherwise.
   */
  void ensureVeterinarianSeatForReactivation(Long userId);
}
