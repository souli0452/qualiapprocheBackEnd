package com.qualiapproche.contexte.service;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.common.messagerie.RessourceSupprimee;
import com.qualiapproche.contexte.client.CircuitClient;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.messagerie.MessageSortant;
import com.qualiapproche.contexte.utils.Saisie;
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

/** Ce que le registre dit au moteur des actions de ses plans : ouvrir leur circuit, les décrire, en changer le titulaire. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitDesActions {

    static final String FAMILLE = "ACTION_ENJEU";
    /** Le fait que le circuit attend pour admettre une réalisation ({@code WorkflowDataInitializer} du moteur). */
    static final String PREUVE_DEPOSEE = "ACTION_PREUVE_DEPOSEE";

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CircuitClient circuit;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final Clock horloge = Clock.systemUTC();

    /**
     * Ouvre le circuit de l'action dans la structure de son processus, dont le pilote vérifiera la
     * réalisation, et au nom du responsable de l'enjeu : une action déclinée lui revient (RG-ENJ-156).
     *
     * <p>Un échec annule l'engagement. Rejouer est sans risque : le moteur rend l'instance déjà ouverte.</p>
     */
    public void ouvrir(ActionEnjeu action, Enjeu enjeu) {
        try {
            action.setWorkflowId(RelaisDeLUtilisateur.auNomDuService(() -> {
                WorkflowSummaryDto aOuvrir = circuit.circuitAOuvrir(FAMILLE);
                circuit.ouvrirAuNomDe(action.getId(), FAMILLE, aOuvrir.getId(), action.getNumero(),
                        action.getProcessusId().toString(), action.getResponsableId().toString(), enjeu.getResponsableId());
                return aOuvrir.getId();
            }));
        } catch (FeignException.NotFound e) {
            throw Saisie.conflit("Aucun circuit des actions d'un enjeu n'est configuré : voyez avec l'administrateur.");
        } catch (FeignException e) {
            log.error("Circuit de l'action {} non ouvert : {}.", action.getNumero(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : l'action n'a pas été engagée, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        decrire(action, enjeu);
        demander("actionConfiee", action, enjeu, "@DEMANDEUR", null);
    }

    void decrire(ActionEnjeu action, Enjeu enjeu) {
        boiteDEnvoi.deposer(AdressesMessagerie.DESCRIPTIONS_DES_DOSSIERS, AdressesMessagerie.TYPE_DESCRIPTION_DU_DOSSIER,
                DescriptionDuDossier.builder().ressourceId(action.getId()).valeurs(description(action, enjeu))
                        .decriteLe(Instant.now(horloge)).build());
    }

    void declarerLaPreuve(UUID actionId, boolean deposee) {
        boiteDEnvoi.deposer(AdressesMessagerie.FAITS_DES_DOSSIERS, AdressesMessagerie.TYPE_FAIT_DU_DOSSIER,
                FaitDuDossier.builder().ressourceId(actionId).fait(PREUVE_DEPOSEE).etabli(deposee)
                        .declareLe(Instant.now(horloge)).build());
    }

    /** L'action est annulée : plus personne n'a rien à y décider. Son histoire reste au journal de l'enjeu. */
    void oublier(UUID actionId) {
        boiteDEnvoi.deposer(AdressesMessagerie.RESSOURCES_SUPPRIMEES, AdressesMessagerie.TYPE_RESSOURCE_SUPPRIMEE,
                RessourceSupprimee.builder().ressourceId(actionId).build());
    }

    void changerDeResponsable(ActionEnjeu action, Enjeu enjeu) {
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
        decrire(action, enjeu);
        demander("actionConfiee", action, enjeu, "@DEMANDEUR", null);
    }

    public void rappeler(ActionEnjeu action, Enjeu enjeu, String constat) {
        demander("actionEcheanceProche", action, enjeu, null, constat);
    }

    public void relancer(ActionEnjeu action, Enjeu enjeu, String constat, boolean prevenirLaQualite) {
        demander("actionEnRetard", action, enjeu, prevenirLaQualite ? "@DEMANDEUR,RESPONSABLE_QUALITE" : "@DEMANDEUR", constat);
    }

    /** Le courriel porte lui-même ce qu'il dit : rien n'assure que la description soit arrivée avant lui. */
    private void demander(String modele, ActionEnjeu action, Enjeu enjeu, String copies, String constat) {
        Map<String, String> valeurs = description(action, enjeu);
        if (constat != null) {
            valeurs.put("observation", constat);
        }
        boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                DemandeDeCourriel.builder().modele(modele).typeRessource(FAMILLE).ressourceId(action.getId())
                        .destinataires("@RESPONSABLE").copies(copies).valeurs(valeurs).build());
    }

    /** L'intitulé d'un enjeu confidentiel ne sort pas du module : sa référence suffit (RG-ENJ-095). */
    static Map<String, String> description(ActionEnjeu action, Enjeu enjeu) {
        Map<String, String> valeurs = new LinkedHashMap<>();
        valeurs.put("reference", action.getNumero());
        valeurs.put("intitule", action.getIntitule());
        valeurs.put("origine", enjeu.isConfidentiel() ? enjeu.getReference() : enjeu.getReference() + " — " + enjeu.getIntitule());
        valeurs.put("processus", action.getProcessusLibelle());
        valeurs.put("echeanceAction", action.getDateEcheance() == null ? null : action.getDateEcheance().format(JOUR));
        valeurs.put("critereEfficacite", action.getCritereEfficacite());
        valeurs.put("responsable", action.getResponsableNom());
        valeurs.put("responsableId", action.getResponsableId() == null ? null : action.getResponsableId().toString());
        valeurs.put("demandeurId", enjeu.getResponsableId());
        valeurs.values().removeIf(v -> v == null || v.isBlank());
        return valeurs;
    }
}
