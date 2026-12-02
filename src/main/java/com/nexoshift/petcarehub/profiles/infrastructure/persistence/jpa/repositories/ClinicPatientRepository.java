package com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories;

import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Clinic;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.ClinicPatient;
import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Pet;
import com.nexoshift.petcarehub.profiles.domain.model.queries.GetPatientClinicsByPetIdQuery;
import com.nexoshift.petcarehub.profiles.domain.model.queries.GetPatientPetsByClinicIdQuery;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.ClinicId;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.PetId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing clinic patient registrations.
 */
@Repository
public interface ClinicPatientRepository extends JpaRepository<ClinicPatient, Long> {

    boolean existsByClinicIdAndPetId(ClinicId clinicId, PetId petId);

    List<ClinicPatient> findByClinicId(ClinicId clinicId);

    List<ClinicPatient> findByPetId(PetId petId);

    // Active patients only: a discharged link (dischargedAt not null) no longer gives access.

    boolean existsByClinicIdAndPetIdAndDischargedAtIsNull(ClinicId clinicId, PetId petId);

    List<ClinicPatient> findByClinicIdAndDischargedAtIsNull(ClinicId clinicId);

    List<ClinicPatient> findByPetIdAndDischargedAtIsNull(PetId petId);

    Optional<ClinicPatient> findFirstByClinicIdAndPetIdOrderByIdDesc(ClinicId clinicId, PetId petId);
}
