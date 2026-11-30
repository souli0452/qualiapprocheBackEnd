package com.qualiapproche.planification.pilotage.processus;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.common.utils.SecurityUtils;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les processus qu'un utilisateur peut ouvrir dans l'espace de pilotage (UC-01).
 *
 * <p>Pas de table d'habilitation : un pilote ou un copilote l'est de la structure à laquelle il
 * appartient (rôles PILOTE et COPILOTE, attribués dans l'administration des utilisateurs). La
 * portée {@code portee-toutes-structures} — responsable qualité, direction — ouvre tous les
 * processus de la direction en consultation.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessusService {

    static final String ROLE_PILOTE = "PILOTE";
    static final String ROLE_COPILOTE = "COPILOTE";
    private static final String TYPE_PROCESSUS = "SERVICE";
    private static final int TOUS = 500;

    private final ReferentielClient referentiel;
    private final AnnuaireClient annuaire;
    private final PermissionChecker perm;

    /** Le sélecteur : un seul processus pour un pilote ou un copilote, tous pour une portée globale. */
    public List<ProcessusPiloteDto> mesProcessus() {
        UUID directionId = DirectionCourante.exiger();
        UUID maStructure = maStructure();
        RoleSurLeProcessus monRole = monRole();

        if (perm.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            return lireLeReferentiel(() -> referentiel.structures(TYPE_PROCESSUS, directionId, TOUS)).content().stream()
                    .map(s -> versDto(s, monRole != null && s.getId().equals(maStructure)
                            ? monRole : RoleSurLeProcessus.CONSULTATION))
                    .sorted(Comparator.comparing(ProcessusPiloteDto::libelleLong,
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                    .toList();
        }
        if (monRole == null || maStructure == null) {
            return List.of();
        }
        return List.of(versDto(lireLeReferentiel(() -> referentiel.structure(maStructure)), monRole));
    }

    /** Pilotes et copilotes d'un processus que l'utilisateur peut ouvrir. */
    public EquipeDuProcessusDto equipe(UUID processusId) {
        exigerAcces(processusId);
        return new EquipeDuProcessusDto(processusId,
                porteurs(ROLE_PILOTE, processusId), porteurs(ROLE_COPILOTE, processusId));
    }

    /**
     * Refuse un processus que l'utilisateur ne peut pas ouvrir — comme s'il n'existait pas.
     *
     * <p>La portée globale ne vérifie pas que le processus est de la direction de l'appelant : les
     * données lues sont, elles, toujours bornées à sa direction.</p>
     */
    public void exigerAcces(UUID processusId) {
        boolean sien = monRole() != null && Objects.equals(processusId, maStructure());
        if (!sien && !perm.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            throw new BusinessException("Aucun processus ne porte cet identifiant : " + processusId, HttpStatus.NOT_FOUND);
        }
        DirectionCourante.exiger();
    }

    /**
     * Refuse à qui n'est pas pilote de ce processus : définir les objectifs et les indicateurs, et
     * valider les résultats, lui sont réservés (rôle PILOTE dans la structure du processus).
     */
    public void exigerPilote(UUID processusId) {
        exigerAcces(processusId);
        if (!perm.detient(ROLE_PILOTE) || !Objects.equals(processusId, maStructure())) {
            throw new BusinessException("Cette action est réservée au pilote du processus.", HttpStatus.FORBIDDEN);
        }
    }

    /** L'appelant est-il pilote ou copilote de ce processus ? Sans refus : la saisie admet aussi le responsable de la mesure. */
    public boolean estPiloteOuCopilote(UUID processusId) {
        return monRole() != null && Objects.equals(processusId, maStructure());
    }

    /** L'identification du processus (bandeau Z1), à titre de quoi l'appelant l'ouvre. */
    public ProcessusPiloteDto identite(UUID processusId) {
        exigerAcces(processusId);
        RoleSurLeProcessus role = estPiloteOuCopilote(processusId) ? monRole() : RoleSurLeProcessus.CONSULTATION;
        return versDto(lireLeReferentiel(() -> referentiel.structure(processusId)), role);
    }

    /** Le sigle du processus, qui entre dans les codes OBJ-… et IND-…. */
    public String sigle(UUID processusId) {
        return lireLeReferentiel(() -> referentiel.structure(processusId)).getLibelleCourt();
    }

    private RoleSurLeProcessus monRole() {
        if (perm.detient(ROLE_PILOTE)) {
            return RoleSurLeProcessus.PILOTE;
        }
        if (perm.detient(ROLE_COPILOTE)) {
            return RoleSurLeProcessus.COPILOTE;
        }
        return null;
    }

    private static UUID maStructure() {
        String structureId = SecurityUtils.getCurrentUserStructureId();
        try {
            return structureId == null ? null : UUID.fromString(structureId);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Les porteurs d'un rôle ; l'annuaire indisponible n'empêche pas d'ouvrir le tableau de bord. */
    private List<DestinataireDto> porteurs(String role, UUID processusId) {
        try {
            List<DestinataireDto> porteurs = annuaire.porteursDuRole(role, processusId.toString());
            return porteurs == null ? List.of() : porteurs;
        } catch (FeignException e) {
            log.warn("Porteurs du rôle {} dans {} illisibles : {}", role, processusId, e.getMessage());
            return List.of();
        }
    }

    private static <T> T lireLeReferentiel(Supplier<T> lecture) {
        try {
            return lecture.get();
        } catch (FeignException e) {
            log.warn("Référentiel des processus illisible : {}", e.getMessage());
            throw new BusinessException("Le référentiel des processus est momentanément indisponible.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static ProcessusPiloteDto versDto(StructureDto structure, RoleSurLeProcessus role) {
        return new ProcessusPiloteDto(structure.getId(), structure.getLibelleCourt(), structure.getLibelleLong(),
                structure.getTypeProcessusLibelle(), role);
    }
}
