package com.nexoshift.petcarehub.profiles.application.internal.outboundservices.acl;

import com.nexoshift.petcarehub.clinicalattention.interfaces.acl.ClinicalAttentionContextFacade;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

/**
 * Anti-corruption layer from Profiles to Clinical Attention. The facade is injected
 * {@code @Lazy} because Clinical Attention also depends on Profiles (no circular beans).
 */
@Service("profilesClinicalAttentionExternalService")
public class ClinicalAttentionExternalService {

    private final ClinicalAttentionContextFacade clinicalAttentionContextFacade;

    public ClinicalAttentionExternalService(
            @Lazy ClinicalAttentionContextFacade clinicalAttentionContextFacade) {
        this.clinicalAttentionContextFacade = clinicalAttentionContextFacade;
    }

    /** True when the pet has a CREATED or IN_PROGRESS consultation in the clinic. */
    public boolean hasOpenConsultationInClinic(Long petId, Long clinicId) {
        return clinicalAttentionContextFacade.hasOpenConsultationInClinic(petId, clinicId);
    }
}
