package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EnjeuRepository extends JpaRepository<Enjeu, UUID>, JpaSpecificationExecutor<Enjeu> {

    Optional<Enjeu> findByIdAndDirectionId(UUID id, UUID directionId);

    /** L'enjeu, tenu jusqu'à la fin de la transaction : ses actions s'examinent l'une après l'autre. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Enjeu e where e.id = :id")
    Optional<Enjeu> verrouiller(@Param("id") UUID id);

    List<Enjeu> findAllByDirectionIdAndIdIn(UUID directionId, Collection<UUID> ids);

    /** Les enjeux qu'une saisie nouvelle pourrait répéter : tous, sauf les rejetés. */
    List<Enjeu> findAllByDirectionIdAndStatutNot(UUID directionId, StatutEnjeu statut);

    /** Le registre validé, archivés et enjeux en revue compris : tout ce qui a été validé un jour. */
    List<Enjeu> findAllByDirectionIdAndDateDerniereRevueIsNotNullOrderByReference(UUID directionId);

    List<Enjeu> findAllByDirectionIdAndArchiveFalseAndStatutNotOrderByReference(UUID directionId, StatutEnjeu statut);

    List<Enjeu> findAllByStatutAndArchiveFalseAndCreatedAtBetween(StatutEnjeu statut, LocalDateTime debut, LocalDateTime fin);

    /** Les enjeux dont la revue est échue ou approche. */
    List<Enjeu> findAllByStatutInAndArchiveFalseAndDateProchaineRevueLessThanEqual(Collection<StatutEnjeu> statuts, LocalDate jour);

    boolean existsByDirectionIdAndLieClimatTrueAndArchiveFalseAndNiveauPertinenceAndDateDerniereRevueIsNotNull(
            UUID directionId, NiveauPertinence niveau);
}
