package com.nexoshift.petcarehub.clinicalattention.domain.services;

import com.nexoshift.petcarehub.clinicalattention.domain.model.aggregates.ClinicalConsultation;
import com.nexoshift.petcarehub.clinicalattention.domain.model.queries.GetAuthorizedClinicalConsultationByIdQuery;
import com.nexoshift.petcarehub.clinicalattention.domain.model.queries.GetClinicalConsultationByIdQuery;
import com.nexoshift.petcarehub.clinicalattention.domain.model.queries.GetClinicalConsultationsByClinicIdQuery;
import com.nexoshift.petcarehub.clinicalattention.domain.model.queries.GetClinicalConsultationsByPetIdQuery;
import com.nexoshift.petcarehub.clinicalattention.domain.model.queries.GetClinicalConsultationsByVeterinarianIdQuery;
import com.nexoshift.petcarehub.clinicalattention.domain.model.queries.GetCompletedClinicalConsultationsByPetIdQuery;
import com.nexoshift.petcarehub.clinicalattention.domain.model.queries.GetOpenClinicalConsultationsByPetIdQuery;
import java.util.List;
import java.util.Optional;

public interface ClinicalConsultationQueryService {

  /** Uso interno (fachada para otros BCs): no valida quién pregunta. */
  Optional<ClinicalConsultation> handle(GetClinicalConsultationByIdQuery query);

  /** Uso de la API REST: empty si no existe; lanza ForbiddenException si no puede verla. */
  Optional<ClinicalConsultation> handle(GetAuthorizedClinicalConsultationByIdQuery query);

  List<ClinicalConsultation> handle(GetClinicalConsultationsByPetIdQuery query);

  List<ClinicalConsultation> handle(GetClinicalConsultationsByVeterinarianIdQuery query);

  List<ClinicalConsultation> handle(GetCompletedClinicalConsultationsByPetIdQuery query);

  /** Internal (facade): open consultations of a pet, no permission check. */
  List<ClinicalConsultation> handle(GetOpenClinicalConsultationsByPetIdQuery query);

  /** Agenda of a clinic; ForbiddenException when the requester is not a vet of that clinic. */
  List<ClinicalConsultation> handle(GetClinicalConsultationsByClinicIdQuery query);
}
