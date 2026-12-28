package com.qualiapproche.contexte.service;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.client.AnnuaireClient;
import com.qualiapproche.contexte.client.ReferentielClient;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.utils.Saisie;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Les personnes et les structures qu'une fiche désigne, vérifiées auprès de l'annuaire et du
 * référentiel : un identifiant saisi à la main ne rattache pas un enjeu au processus d'un autre
 * organisme, ni ne le confie à une personne inconnue.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Organisme {

    private static final String TYPE_PROCESSUS = "SERVICE";
    private static final String TYPE_DIRECTION = "DIRECTION";

    private final AnnuaireClient annuaire;
    private final ReferentielClient referentiel;

    /** Le nom d'une personne active de la direction ; sinon un refus qui dit pourquoi. */
    public String exigerPersonne(String utilisateurId) {
        Map<?, ?> fiche = fiche(utilisateurId);
        if (fiche == null || fiche.get("userId") == null) {
            throw Saisie.refus("Aucun utilisateur ne porte cet identifiant : " + utilisateurId);
        }
        if (Boolean.FALSE.equals(fiche.get("enabled"))) {
            throw Saisie.refus("Ce compte est désactivé : il ne peut pas être désigné.");
        }
        UUID structureId = uuid(texte(fiche.get("structure")));
        StructureDto structure = structureId == null ? null : structure(structureId);
        if (structure == null || !maDirection().equals(directionDe(structure))) {
            throw Saisie.refus("Cette personne n'est pas rattachée à votre organisation.");
        }
        return nom(fiche);
    }

    /** La personne retenue : celle qu'on demande, vérifiée auprès de l'annuaire ; sinon celle qui est en place. */
    public UUID personneRetenue(UUID demandee, UUID enPlace) {
        if (demandee == null || demandee.equals(enPlace)) {
            return enPlace;
        }
        exigerPersonne(demandee.toString());
        return demandee;
    }

    /** Le nom d'une personne déjà désignée, ou {@code null} : il ne manquera que l'affichage. */
    public String nomOuRien(String utilisateurId) {
        try {
            Map<?, ?> fiche = fiche(utilisateurId);
            return fiche == null ? null : nom(fiche);
        } catch (RuntimeException e) {
            log.warn("Nom de l'utilisateur {} non relevé : {}", utilisateurId, e.getMessage());
            return null;
        }
    }

    /** L'adresse d'une personne déjà désignée, ou {@code null} : le courriel ne partira pas, le geste reste. */
    public String courrielOuRien(String utilisateurId) {
        try {
            Map<?, ?> fiche = fiche(utilisateurId);
            String adresse = fiche == null ? "" : texte(fiche.get("email"));
            return adresse.isEmpty() ? null : adresse;
        } catch (RuntimeException e) {
            log.warn("Courriel de l'utilisateur {} non relevé : {}", utilisateurId, e.getMessage());
            return null;
        }
    }

    public StructureConcernee exigerProcessus(UUID id) {
        StructureDto structure = structure(id);
        if (structure == null || !TYPE_PROCESSUS.equalsIgnoreCase(structure.getTypeStructure())
                || !maDirection().equals(directionDe(structure))) {
            throw Saisie.refus("Aucun processus de votre organisation ne porte cet identifiant : " + id);
        }
        return concernee(structure);
    }

    public StructureConcernee exigerEntite(UUID id) {
        StructureDto structure = structure(id);
        if (structure == null || !maDirection().equals(directionDe(structure))) {
            throw Saisie.refus("Aucune entité de votre organisation ne porte cet identifiant : " + id);
        }
        return concernee(structure);
    }

    /** L'organisme entier, retenu quand la fiche ne nomme aucune entité. */
    public StructureConcernee organismeEntier() {
        return exigerEntite(maDirection());
    }

    /**
     * La direction de l'appelant, telle que le référentiel la connaît. Sans {@code direction_id} dans
     * le jeton, la direction courante n'est que sa structure : on remonte à celle qui la rattache.
     */
    private UUID maDirection() {
        UUID courante = DirectionCourante.exiger();
        if (SecurityUtils.getJwt() == null || SecurityUtils.getJwt().getClaimAsString("direction_id") != null) {
            return courante;
        }
        StructureDto structure = structure(courante);
        UUID direction = structure == null ? null : directionDe(structure);
        return direction == null ? courante : direction;
    }

    private Map<?, ?> fiche(String utilisateurId) {
        try {
            Map<String, Object> reponse = annuaire.utilisateur(utilisateurId);
            Object donnees = reponse == null ? null : reponse.getOrDefault("data", reponse);
            return donnees instanceof Map<?, ?> fiche ? fiche : null;
        } catch (FeignException.NotFound e) {
            return null;
        } catch (FeignException e) {
            log.warn("Annuaire illisible pour l'utilisateur {} : {}", utilisateurId, e.getMessage());
            throw new BusinessException("L'annuaire des utilisateurs est momentanément indisponible.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private StructureDto structure(UUID id) {
        try {
            return referentiel.structure(id);
        } catch (FeignException.NotFound e) {
            return null;
        } catch (FeignException e) {
            log.warn("Référentiel illisible pour la structure {} : {}", id, e.getMessage());
            throw new BusinessException("Le référentiel des structures est momentanément indisponible.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static UUID directionDe(StructureDto structure) {
        return TYPE_DIRECTION.equalsIgnoreCase(structure.getTypeStructure()) ? structure.getId() : structure.getDirectionId();
    }

    private static StructureConcernee concernee(StructureDto s) {
        return new StructureConcernee(s.getId(), s.getLibelleCourt(),
                s.getLibelleLong() != null ? s.getLibelleLong() : s.getLibelleCourt());
    }

    private static String nom(Map<?, ?> fiche) {
        String nom = (texte(fiche.get("firstName")) + " " + texte(fiche.get("lastName"))).strip();
        return nom.isBlank() ? texte(fiche.get("email")) : nom;
    }

    private static UUID uuid(String valeur) {
        try {
            return valeur.isBlank() ? null : UUID.fromString(valeur);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String texte(Object valeur) {
        return valeur == null ? "" : valeur.toString().strip();
    }
}
