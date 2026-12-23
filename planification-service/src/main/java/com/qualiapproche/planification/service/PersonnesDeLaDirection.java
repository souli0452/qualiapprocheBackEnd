package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.client.AnnuaireClient;
import com.qualiapproche.planification.client.ReferentielClient;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Une personne que le module va charger d'un rôle — pilote, copilote, autorité de validation — est
 * vérifiée auprès de l'annuaire et du référentiel : elle existe, son compte est actif, et elle est
 * rattachée à la direction du processus.
 *
 * <p>Un seul endroit pour cette règle : la nomination (UC-20) et le choix de l'autorité de la double
 * validation la tiennent de la même façon, et un identifiant saisi à la main n'y passe pas sans
 * contrôle.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PersonnesDeLaDirection {

    private final AnnuaireClient annuaire;
    private final ReferentielClient referentiel;
    private final ProcessusService processus;

    /** La personne telle que l'annuaire la connaît : son nom et son courriel, relevés pour l'affichage. */
    public record Personne(String id, String nom, String email) {
    }

    /**
     * La personne, si l'annuaire la connaît, active, et rattachée à cette direction ; sinon un refus
     * (400) qui dit pourquoi. L'annuaire ou le référentiel injoignable : 503.
     */
    public Personne exiger(String utilisateurId, UUID directionDuProcessus) {
        Map<?, ?> fiche;
        try {
            Map<String, Object> reponse = annuaire.utilisateur(utilisateurId);
            Object donnees = reponse == null ? null : reponse.getOrDefault("data", reponse);
            fiche = donnees instanceof Map<?, ?> m ? m : null;
        } catch (FeignException.NotFound e) {
            fiche = null;
        } catch (FeignException e) {
            log.warn("Annuaire illisible pour l'utilisateur {} : {}", utilisateurId, e.getMessage());
            throw new BusinessException("L'annuaire des utilisateurs est momentanément indisponible.", HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (fiche == null || fiche.get("userId") == null) {
            throw refus("Aucun utilisateur ne porte cet identifiant : " + utilisateurId);
        }
        if (Boolean.FALSE.equals(fiche.get("enabled"))) {
            throw refus("Ce compte est désactivé : il ne peut pas être nommé.");
        }
        if (!Objects.equals(directionDeLaStructure(texte(fiche.get("structure"))), directionDuProcessus)) {
            throw refus("Cette personne n'est pas rattachée à la direction du processus.");
        }
        String email = texte(fiche.get("email"));
        String nom = String.join(" ", List.of(texte(fiche.get("firstName")), texte(fiche.get("lastName")))
                .stream().filter(t -> !t.isBlank()).toList());
        return new Personne(utilisateurId, nom.isBlank() ? email : nom, email.isBlank() ? null : email);
    }

    /**
     * Le nom d'une personne déjà désignée, pour l'affichage ; {@code null} si l'annuaire ne le rend
     * pas. Rien n'est refusé ici : la désignation a eu lieu, il ne manquera que le nom.
     */
    public String nomOuRien(String utilisateurId) {
        try {
            Map<String, Object> reponse = annuaire.utilisateur(utilisateurId);
            Object donnees = reponse == null ? null : reponse.getOrDefault("data", reponse);
            if (!(donnees instanceof Map<?, ?> fiche)) {
                return null;
            }
            String nom = (texte(fiche.get("firstName")) + " " + texte(fiche.get("lastName"))).strip();
            return nom.isBlank() ? null : nom;
        } catch (RuntimeException e) {
            log.warn("Nom de l'utilisateur {} non relevé : {}", utilisateurId, e.getMessage());
            return null;
        }
    }

    private UUID directionDeLaStructure(String structureId) {
        if (structureId.isBlank()) {
            return null;
        }
        try {
            StructureDto structure = referentiel.structure(UUID.fromString(structureId));
            return structure == null ? null : processus.directionDe(structure);
        } catch (IllegalArgumentException | FeignException.NotFound e) {
            return null;
        } catch (FeignException e) {
            throw new BusinessException("Le référentiel des processus est momentanément indisponible.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static String texte(Object valeur) {
        return valeur == null ? "" : valeur.toString().strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
