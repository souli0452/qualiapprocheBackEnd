package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.planification.client.CircuitClient;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.messagerie.MessageSortant;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Les appels au circuit OPPORTUNITE. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitDesOpportunites {

    static final String FAMILLE = "OPPORTUNITE";
    /** La cible du circuit de réexamen ({@code WorkflowDataInitializer.CIBLE_REEXAMEN_OPPORTUNITE}). */
    static final String CIBLE_REEXAMEN = "REEXAMEN";

    private final CircuitClient circuit;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final Clock horloge = Clock.systemUTC();

    public void ouvrir(Opportunite opportunite) {
        try {
            WorkflowSummaryDto aOuvrir = circuit.circuitAOuvrir(FAMILLE);
            circuit.ouvrir(opportunite.getId(), FAMILLE, aOuvrir.getId(), opportunite.getReference(),
                    opportunite.getProcessusId().toString(), opportunite.getPorteurId());
        } catch (FeignException.NotFound e) {
            throw new BusinessException("Aucun circuit des opportunités n'est configuré : voyez avec l'administrateur.",
                    HttpStatus.CONFLICT);
        } catch (FeignException e) {
            throw indisponible("ouvert", opportunite, e);
        }
    }

    /**
     * Ouvre le circuit de réexamen, qui commence à la décision (guide du module, « Réexamen »).
     *
     * <p>Le moteur rend le circuit par défaut quand aucun n'est réservé au réexamen : l'ouvrir
     * renverrait l'opportunité à l'identification. La cible rendue est donc vérifiée. Rejouer
     * l'ouverture après un échec est sans effet : le moteur rend l'instance déjà ouverte.</p>
     */
    public void ouvrirALaDecision(Opportunite opportunite) {
        try {
            WorkflowSummaryDto aOuvrir = circuit.circuitReserve(FAMILLE, CIBLE_REEXAMEN);
            if (aOuvrir == null || !CIBLE_REEXAMEN.equals(aOuvrir.getCibleId())) {
                throw new BusinessException("Aucun circuit de réexamen des opportunités n'est configuré : voyez avec "
                        + "l'administrateur.", HttpStatus.CONFLICT);
            }
            circuit.ouvrir(opportunite.getId(), FAMILLE, aOuvrir.getId(), opportunite.getReference(),
                    opportunite.getProcessusId().toString(), opportunite.getPorteurId());
        } catch (FeignException e) {
            throw indisponible("rouvert pour décision", opportunite, e);
        }
    }

    /** Annonce le réexamen : l'ouverture d'un circuit ne franchit aucune étape, le moteur n'en dit rien (M8). */
    public void annoncerLeReexamen(UUID opportuniteId, String motif) {
        boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                DemandeDeCourriel.builder().modele("opportuniteAReexaminer").typeRessource(FAMILLE)
                        .ressourceId(opportuniteId).destinataires("DIRECTION").copies("@PORTEUR")
                        .valeurs(Map.of("observation", motif)).build());
    }

    public void declarer(UUID opportuniteId, String fait, boolean etabli) {
        boiteDEnvoi.deposer(AdressesMessagerie.FAITS_DES_DOSSIERS, AdressesMessagerie.TYPE_FAIT_DU_DOSSIER,
                FaitDuDossier.builder().ressourceId(opportuniteId).fait(fait).etabli(etabli)
                        .declareLe(Instant.now(horloge)).build());
    }

    /** Ce que les courriels du circuit disent du dossier : la description entière, qui remplace la précédente. */
    public void decrire(UUID opportuniteId, Map<String, String> valeurs) {
        boiteDEnvoi.deposer(AdressesMessagerie.DESCRIPTIONS_DES_DOSSIERS, AdressesMessagerie.TYPE_DESCRIPTION_DU_DOSSIER,
                DescriptionDuDossier.builder().ressourceId(opportuniteId).valeurs(valeurs)
                        .decriteLe(Instant.now(horloge)).build());
    }

    public boolean designerTitulaire(UUID opportuniteId, String titulaireId) {
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                circuit.designerTitulaire(opportuniteId, titulaireId);
                return null;
            });
            return true;
        } catch (RuntimeException e) {
            log.error("Titulaire de l'opportunité {} non désigné ({}) : {}.", opportuniteId, titulaireId, e.getMessage());
            return false;
        }
    }

    private static BusinessException indisponible(String action, Opportunite opportunite, Exception cause) {
        return new BusinessException("Le circuit de l'opportunité " + opportunite.getReference() + " n'a pas pu être "
                + action + " : " + cause.getMessage(), HttpStatus.SERVICE_UNAVAILABLE);
    }
}
