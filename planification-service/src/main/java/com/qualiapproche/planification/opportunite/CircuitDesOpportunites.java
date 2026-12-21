package com.qualiapproche.planification.opportunite;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.common.messagerie.PlansAEngager;
import com.qualiapproche.common.utils.OrigineDuPlan;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.pilotage.resultat.CircuitClient;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Les appels au circuit OPPORTUNITE et aux plans d'action de la source OPPORTUNITE. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitDesOpportunites {

    static final String FAMILLE = "OPPORTUNITE";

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

    /** Rouvre une instance et franchit Identification puis Évaluation pour la placer à la Décision. */
    public void ouvrirALaDecision(Opportunite opportunite) {
        ouvrir(opportunite);
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                circuit.valider(opportunite.getId(), WorkflowValidationRequestDto.builder()
                        .comments("Réexamen à échéance : identification reprise automatiquement.").build());
                circuit.valider(opportunite.getId(), WorkflowValidationRequestDto.builder()
                        .comments("Réexamen à échéance : évaluation existante soumise à une nouvelle décision.").build());
                return null;
            });
        } catch (RuntimeException e) {
            throw indisponible("rouvert pour décision", opportunite, e);
        }
    }

    public void declarer(UUID opportuniteId, String fait, boolean etabli) {
        boiteDEnvoi.deposer(AdressesMessagerie.FAITS_DES_DOSSIERS, AdressesMessagerie.TYPE_FAIT_DU_DOSSIER,
                FaitDuDossier.builder().ressourceId(opportuniteId).fait(fait).etabli(etabli)
                        .declareLe(Instant.now(horloge)).build());
    }

    public void engagerLesPlans(Opportunite opportunite) {
        String auteur = SecurityUtils.getAuteurId();
        boiteDEnvoi.deposer(AdressesMessagerie.PLANS_A_ENGAGER, AdressesMessagerie.TYPE_PLANS_A_ENGAGER,
                PlansAEngager.builder()
                        .origine(OrigineDuPlan.OPPORTUNITE)
                        .sourceId(opportunite.getId())
                        .auteurId(auteur != null ? auteur : opportunite.getPorteurId())
                        .auteurNom(auteur != null ? SecurityUtils.getAuteurNom() : opportunite.getPorteurNom())
                        .directionId(opportunite.getDirectionId())
                        .build());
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
