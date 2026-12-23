package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.HabilitationProcessus;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HabilitationProcessusRepository extends JpaRepository<HabilitationProcessus, UUID> {

    /** Les habilitations en cours d'une personne, tous processus de sa direction confondus. */
    List<HabilitationProcessus> findAllByDirectionIdAndUtilisateurIdAndDateFinIsNull(UUID directionId, String utilisateurId);

    /** L'équipe en cours d'un processus. Sans direction : la ronde des alertes n'a pas de jeton. */
    List<HabilitationProcessus> findAllByStructureIdAndDateFinIsNullOrderByRoleAscUtilisateurNomAsc(UUID structureId);

    /** Toutes les habilitations d'un processus, les plus récentes d'abord : l'historique. */
    List<HabilitationProcessus> findAllByDirectionIdAndStructureIdOrderByDateDebutDescCreatedAtDesc(UUID directionId, UUID structureId);

    /** Toutes les habilitations de la direction, en cours ou closes. */
    List<HabilitationProcessus> findAllByDirectionIdOrderByStructureLibelleAscRoleAscUtilisateurNomAsc(UUID directionId);

    List<HabilitationProcessus> findAllByDirectionIdAndDateFinIsNullOrderByStructureLibelleAscRoleAscUtilisateurNomAsc(UUID directionId);

    Optional<HabilitationProcessus> findByStructureIdAndRoleAndDateFinIsNull(UUID structureId, RoleSurLeProcessus role);

    Optional<HabilitationProcessus> findByStructureIdAndUtilisateurIdAndDateFinIsNull(UUID structureId, String utilisateurId);

    /** Le processus a-t-il une équipe nommée ? Dès lors, elle seule compte pour lui. */
    boolean existsByStructureIdAndDateFinIsNull(UUID structureId);
}
