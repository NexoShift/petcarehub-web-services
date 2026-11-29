package com.nexoshift.petcarehub.profiles.infrastructure.persistence.jpa.repositories;

import com.nexoshift.petcarehub.profiles.domain.model.aggregates.Pet;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.OwnerId;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.PetCode;
import com.nexoshift.petcarehub.profiles.domain.model.valueobjects.PetStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing pet profiles.
 */
@Repository
public interface PetRepository extends JpaRepository<Pet, Long> {

    List<Pet> findByOwnerId(OwnerId ownerId);

    boolean existsByOwnerId(OwnerId ownerId);

    /**
     * Counts the pets registered by an owner.
     *
     * @param ownerId the owner identifier
     * @return the number of pets
     */
    long countByOwnerId(OwnerId ownerId);

    /**
     * Counts the pets of an owner that are not archived: only those count for the plan limit.
     * Pets created before 2.1.0 have no status and are active.
     *
     * @param ownerId the owner identifier
     * @return the number of active pets
     */
    default long countActiveByOwnerId(OwnerId ownerId) {
        return countByOwnerIdAndStatusIsNot(ownerId, PetStatus.ARCHIVED);
    }

    @Query("select count(p) from Pet p where p.ownerId = :ownerId"
            + " and (p.status is null or p.status <> :status)")
    long countByOwnerIdAndStatusIsNot(@Param("ownerId") OwnerId ownerId,
                                      @Param("status") PetStatus status);

    /**
     * Checks whether a pet code already exists.
     *
     * @param petCode the pet code
     * @return true if the pet code exists, false otherwise
     */
    boolean existsByPetCode(PetCode petCode);

    /**
     * Finds a pet by its unique code.
     *
     * @param petCode the pet code
     * @return the pet, if found
     */
    Optional<Pet> findByPetCode(PetCode petCode);
}
