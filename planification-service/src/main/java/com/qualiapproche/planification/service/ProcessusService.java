package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.EquipeDuProcessusDto;
import com.qualiapproche.planification.dto.ProcessusPiloteDto;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les processus qu'un utilisateur peut ouvrir dans l'espace de pilotage (UC-01), et à quel titre.
 *
 * <p>Qui pilote quoi se lit dans les habilitations ({@link Habilitations}, UC-20). La portée
 * {@code portee-toutes-structures} — responsable qualité, direction — ouvre en outre tous les
 * processus de la direction en consultation.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessusService {

    private static final String TYPE_PROCESSUS = "SERVICE";
    private static final String TYPE_DIRECTION = "DIRECTION";
    private static final int TOUS = 500;

    private final ReferentielClient referentiel;
    private final Habilitations habilitations;
    private final PermissionChecker perm;

    /** Le sélecteur : les processus où l'on est nommé, et tous ceux de la direction pour une portée globale. */
    public List<ProcessusPiloteDto> mesProcessus() {
        UUID directionId = DirectionCourante.exiger();
        Map<UUID, RoleSurLeProcessus> miens = habilitations.mesProcessus(directionId);

        List<StructureDto> structures;
        if (perm.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            UUID direction = directionDuReferentiel(directionId);
            structures = lireLeReferentiel(() -> referentiel.structures(TYPE_PROCESSUS, direction, TOUS)).content();
            if (structures.isEmpty()) {
                log.warn("Aucun processus (structure SERVICE) rattaché à la direction {} dans le référentiel.", direction);
            }
        } else {
            structures = miens.keySet().stream().map(id -> lireLeReferentiel(() -> referentiel.structure(id))).toList();
        }
        return structures.stream()
                .map(s -> versDto(s, miens.getOrDefault(s.getId(), RoleSurLeProcessus.CONSULTATION)))
                .sorted(Comparator.comparing(ProcessusPiloteDto::libelleLong, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    /** Pilotes et copilotes d'un processus que l'utilisateur peut ouvrir ; l'annuaire indisponible ne bloque pas. */
    public EquipeDuProcessusDto equipe(UUID processusId) {
        exigerAcces(processusId);
        Habilitations.Equipe equipe = habilitations.equipeOuVide(processusId);
        return new EquipeDuProcessusDto(processusId, equipe.pilotes(), equipe.copilotes());
    }

    /**
     * Refuse un processus que l'utilisateur ne peut pas ouvrir — comme s'il n'existait pas.
     *
     * <p>La portée globale ne vérifie pas que le processus est de la direction de l'appelant : les
     * données lues sont, elles, toujours bornées à sa direction.</p>
     */
    public void exigerAcces(UUID processusId) {
        if (habilitations.monRoleSur(processusId).isEmpty() && !perm.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            throw new BusinessException("Aucun processus ne porte cet identifiant : " + processusId, HttpStatus.NOT_FOUND);
        }
        DirectionCourante.exiger();
    }

    /**
     * Refuse à qui n'est pas pilote de ce processus : définir les objectifs et les indicateurs, et
     * valider les résultats, lui sont réservés.
     */
    public void exigerPilote(UUID processusId) {
        exigerAcces(processusId);
        if (habilitations.monRoleSur(processusId).filter(RoleSurLeProcessus.PILOTE::equals).isEmpty()) {
            throw new BusinessException("Cette action est réservée au pilote du processus.", HttpStatus.FORBIDDEN);
        }
    }

    /** L'appelant est-il pilote ou copilote de ce processus ? Sans refus : la saisie admet aussi le responsable de la mesure. */
    public boolean estPiloteOuCopilote(UUID processusId) {
        return habilitations.monRoleSur(processusId).isPresent();
    }

    /** L'appelant voit-il tous les processus de sa direction : le responsable qualité, l'administration ? */
    public boolean porteeGlobale() {
        return perm.detient(PermissionsPortee.TOUTES_STRUCTURES);
    }

    /** L'identification du processus (bandeau Z1), à titre de quoi l'appelant l'ouvre. */
    public ProcessusPiloteDto identite(UUID processusId) {
        exigerAcces(processusId);
        RoleSurLeProcessus role = habilitations.monRoleSur(processusId).orElse(RoleSurLeProcessus.CONSULTATION);
        return versDto(lireLeReferentiel(() -> referentiel.structure(processusId)), role);
    }

    /** Le sigle du processus, qui entre dans les codes OBJ-… et IND-…. */
    public String sigle(UUID processusId) {
        return lireLeReferentiel(() -> referentiel.structure(processusId)).getLibelleCourt();
    }

    /** Les sigles d'une série de processus, lus en un seul appel au référentiel ; vides s'il est muet. */
    public Map<UUID, String> sigles(java.util.Set<UUID> processusIds) {
        if (processusIds == null || processusIds.isEmpty()) {
            return Map.of();
        }
        List<StructureDto> structures;
        try {
            structures = referentiel.structures(TYPE_PROCESSUS, maDirection(), TOUS).content();
        } catch (RuntimeException e) {
            log.warn("Sigles des processus non relevés : {}", e.getMessage());
            return Map.of();
        }
        if (structures == null) {
            return Map.of();
        }
        Map<UUID, String> sigles = new java.util.HashMap<>();
        for (StructureDto structure : structures) {
            if (processusIds.contains(structure.getId())) {
                sigles.put(structure.getId(), structure.getLibelleCourt());
            }
        }
        return sigles;
    }

    /** Un processus du référentiel, pour une nomination : il doit exister et être une structure SERVICE. */
    public StructureDto processusANommer(UUID processusId) {
        StructureDto structure = lireLeReferentiel(() -> referentiel.structure(processusId));
        if (structure == null || !TYPE_PROCESSUS.equalsIgnoreCase(structure.getTypeStructure())) {
            throw new BusinessException("Cette structure n'est pas un processus (type SERVICE) : " + processusId,
                    HttpStatus.BAD_REQUEST);
        }
        return structure;
    }

    /** La direction d'une structure : elle-même si c'en est une, sa direction de rattachement sinon. */
    public UUID directionDe(StructureDto structure) {
        return TYPE_DIRECTION.equalsIgnoreCase(structure.getTypeStructure()) ? structure.getId() : structure.getDirectionId();
    }

    /**
     * La direction de l'appelant, telle que le référentiel la connaît. Le jeton la porte d'ordinaire ({@code direction_id}) ;
     * sans elle, la direction courante n'est que la structure de l'utilisateur, et un service ne
     * rattache aucun processus : on remonte alors à la direction de cette structure.
     */
    public UUID maDirection() {
        return directionDuReferentiel(DirectionCourante.exiger());
    }

    private UUID directionDuReferentiel(UUID directionCourante) {
        if (SecurityUtils.getJwt() == null || SecurityUtils.getJwt().getClaimAsString("direction_id") != null) {
            return directionCourante;
        }
        StructureDto maStructure = lireLeReferentiel(() -> referentiel.structure(directionCourante));
        UUID direction = maStructure == null ? null : directionDe(maStructure);
        return direction != null ? direction : directionCourante;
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
