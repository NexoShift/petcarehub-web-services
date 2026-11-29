package com.nexoshift.petcarehub.iam.infrastructure.acl;

import com.nexoshift.petcarehub.iam.application.internal.outboundservices.acl.ExternalProfilesService;
import com.nexoshift.petcarehub.profiles.interfaces.acl.ProfileContextFacade;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

/**
 * Adapter to the Profiles facade. The facade is injected {@code @Lazy} because Profiles also
 * uses the IAM facade: the proxy breaks the cycle between the two contexts at startup.
 */
@Service("iamProfilesExternalProfilesService")
public class ProfilesExternalProfilesService implements ExternalProfilesService {

  private final ProfileContextFacade profileContextFacade;

  public ProfilesExternalProfilesService(@Lazy ProfileContextFacade profileContextFacade) {
    this.profileContextFacade = profileContextFacade;
  }

  @Override
  public void ensureVeterinarianSeatForReactivation(Long userId) {
    profileContextFacade.ensureVeterinarianSeatForReactivation(userId);
  }
}
