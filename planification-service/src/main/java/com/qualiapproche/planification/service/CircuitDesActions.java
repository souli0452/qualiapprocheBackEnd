package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.common.messagerie.RessourceSupprimee;
import com.qualiapproche.planification.client.CircuitClient;
import com.qualiapproche.planification.entities.ActionDuRegistre;
import com.qualiapproche.planification.messagerie.MessageSortant;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Ce que le registre dit au moteur des actions de ses risques et de ses opportunités. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitDesActions {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CircuitClient circuit;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final Clock horloge = Clock.systemUTC();

    /**
     * Ouvre le circuit de l'action dans la structure de son processus, dont le pilote vérifiera la
     * réalisation, et au nom du responsable du dossier : une action déclinée lui revient.
     *
     * <p>Un échec annule l'engagement. Rejouer est sans risque : le moteur rend l'instance déjà ouverte.</p>
     */
    void ouvrir(ActionDuRegistre action, DossierATraiter dossier) {
        try {
            action.setWorkflowId(RelaisDeLUtilisateur.auNomDuService(() -> {
                WorkflowSummaryDto aOuvrir = circuit.circuitAOuvrir(famille(action));
                circuit.ouvrirAuNomDe(action.getId(), famille(action), aOuvrir.getId(), action.getNumero(),
                        action.getProcessusId().toString(), action.getResponsableId().toString(), dossier.responsableId());
                return aOuvrir.getId();
            }));
        } catch (FeignException.NotFound e) {
            throw new BusinessException("Aucun circuit n'est configuré pour ces actions : voyez avec l'administrateur.",
                    HttpStatus.CONFLICT);
        } catch (FeignException e) {
            log.error("Circuit de l'action {} non ouvert : {}.", action.getNumero(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : l'action n'a pas été engagée, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        decrire(action, dossier);
        demander("actionConfiee", action, dossier, "@DEMANDEUR", null);
    }

    void decrire(ActionDuRegistre action, DossierATraiter dossier) {
        boiteDEnvoi.deposer(AdressesMessagerie.DESCRIPTIONS_DES_DOSSIERS, AdressesMessagerie.TYPE_DESCRIPTION_DU_DOSSIER,
                DescriptionDuDossier.builder().ressourceId(action.getId()).valeurs(description(action, dossier))
                        .decriteLe(Instant.now(horloge)).build());
    }

    /** L'action est annulée : plus personne n'a rien à y décider. Son histoire reste au journal du dossier. */
    void oublier(UUID actionId) {
        boiteDEnvoi.deposer(AdressesMessagerie.RESSOURCES_SUPPRIMEES, AdressesMessagerie.TYPE_RESSOURCE_SUPPRIMEE,
                RessourceSupprimee.builder().ressourceId(actionId).build());
    }

    void changerDeResponsable(ActionDuRegistre action, DossierATraiter dossier) {
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                circuit.designerTitulaire(action.getId(), action.getResponsableId().toString());
                return null;
            });
        } catch (FeignException e) {
            log.error("Titulaire de l'action {} non désigné : {}.", action.getNumero(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : le responsable n'a pas été changé, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        decrire(action, dossier);
        demander("actionConfiee", action, dossier, "@DEMANDEUR", null);
    }

    void rappeler(ActionDuRegistre action, DossierATraiter dossier, String constat) {
        demander("actionEcheanceProche", action, dossier, null, constat);
    }

    void relancer(ActionDuRegistre action, DossierATraiter dossier, String constat, boolean prevenirLeGestionnaire) {
        demander("actionEnRetard", action, dossier, prevenirLeGestionnaire ? "@DEMANDEUR,RISK_MANAGER" : "@DEMANDEUR", constat);
    }

    /** Le courriel porte lui-même ce qu'il dit : rien n'assure que la description soit arrivée avant lui. */
    private void demander(String modele, ActionDuRegistre action, DossierATraiter dossier, String copies, String constat) {
        Map<String, String> valeurs = description(action, dossier);
        if (constat != null) {
            valeurs.put("observation", constat);
        }
        boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                DemandeDeCourriel.builder().modele(modele).typeRessource(famille(action)).ressourceId(action.getId())
                        .destinataires("@RESPONSABLE").copies(copies).valeurs(valeurs).build());
    }

    static String famille(ActionDuRegistre action) {
        return "ACTION_" + action.getTypeDossier().name();
    }

    static Map<String, String> description(ActionDuRegistre action, DossierATraiter dossier) {
        Map<String, String> valeurs = new LinkedHashMap<>();
        valeurs.put("reference", action.getNumero());
        valeurs.put("intitule", action.getIntitule());
        valeurs.put("origine", dossier.reference() + " — " + dossier.intitule());
        valeurs.put("processus", action.getProcessusLibelle());
        valeurs.put("echeanceAction", action.getDateEcheance() == null ? null : action.getDateEcheance().format(JOUR));
        valeurs.put("critereEfficacite", action.getCritereEfficacite());
        valeurs.put("responsable", action.getResponsableNom());
        valeurs.put("responsableId", action.getResponsableId() == null ? null : action.getResponsableId().toString());
        valeurs.put("demandeurId", dossier.responsableId());
        valeurs.values().removeIf(v -> v == null || v.isBlank());
        return valeurs;
    }
}
