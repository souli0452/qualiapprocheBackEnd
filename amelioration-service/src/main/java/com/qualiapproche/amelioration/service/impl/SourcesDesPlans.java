package com.qualiapproche.amelioration.service.impl;

import com.qualiapproche.amelioration.client.RisquesClient;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.utils.OrigineDuPlan;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;
import java.util.UUID;

/**
 * Les sources d'un plan d'action tenues hors de ce service : un risque, bientôt une opportunité.
 *
 * <p>Ce service ne les détient pas ; il les lit chez leur module, au nom de l'appelant, pour
 * savoir si elles existent, si l'appelant peut les voir, et si elles admettent encore des actions.
 * Les non-conformités, tenues ici, restent contrôlées par {@link AccesAuxDossiers}.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SourcesDesPlans {

    /** Permission du registre qui autorise à constituer le plan de traitement d'un risque. */
    static final String TRAITEMENT_DES_RISQUES = "risque-treat";

    private static final String INTROUVABLE = "Ce dossier n'existe pas.";

    /**
     * Les étapes où le plan de traitement se constitue : l'analyse le propose, la validation peut
     * le compléter, le traitement et la réévaluation y ajoutent des actions.
     */
    private static final Set<String> STATUTS_OUVERTS_AUX_ACTIONS =
            Set.of("EN_ANALYSE", "A_VALIDER", "EN_TRAITEMENT", "A_REEVALUER");

    /** L'étape où les actions sont exécutoires : une action ajoutée alors est engagée aussitôt. */
    private static final String EN_TRAITEMENT = "EN_TRAITEMENT";

    private final RisquesClient risques;
    private final PermissionChecker permissions;

    /** Ce que le plan retient de sa source. */
    public record Source(OrigineDuPlan origine, UUID id, String reference, String processusLibelle,
                         String statut, String option) {

        /** Une action ajoutée maintenant doit-elle être confiée aussitôt à son responsable ? */
        public boolean actionsExecutoires() {
            return EN_TRAITEMENT.equals(statut);
        }
    }

    /** Exige que la source existe et que l'appelant puisse la lire ; 404 sinon. */
    public Source exigerLisible(OrigineDuPlan origine, UUID id) {
        if (origine == null || id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Un plan d'action doit désigner ce qui le motive.");
        }
        return switch (origine) {
            case RISQUE -> risque(id);
            case NC -> throw new IllegalArgumentException("Les non-conformités se contrôlent dans AccesAuxDossiers.");
            case OPPORTUNITE, AUDIT -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les plans d'action ne se rattachent pas encore à cette origine : " + origine + ".");
        };
    }

    /**
     * Exige que l'appelant puisse ajouter une action à cette source, à ce stade.
     *
     * <p>Un risque accepté n'a pas de plan de traitement : c'est le sens de l'option. Un risque
     * clos, rejeté ou sous surveillance n'en reçoit plus ; il faut le rouvrir.</p>
     */
    public Source exigerOuverteAuxActions(OrigineDuPlan origine, UUID id) {
        Source source = exigerLisible(origine, id);
        if (origine == OrigineDuPlan.RISQUE) {
            if (!permissions.detient(TRAITEMENT_DES_RISQUES)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Constituer le plan de traitement d'un risque demande la permission « " + TRAITEMENT_DES_RISQUES + " ».");
            }
            if ("ACCEPTER".equals(source.option())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Ce risque est accepté : il n'appelle pas d'action. Changez d'abord l'option de traitement.");
            }
            if (!STATUTS_OUVERTS_AUX_ACTIONS.contains(source.statut())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Le risque " + source.reference() + " n'admet pas d'action à ce stade.");
            }
        }
        return source;
    }

    private Source risque(UUID id) {
        RisquesClient.RisqueLu lu;
        try {
            lu = risques.lire(id);
        } catch (FeignException.NotFound | FeignException.Forbidden e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, INTROUVABLE);
        } catch (FeignException e) {
            log.error("Registre des risques indisponible pour {} : {}.", id, e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le registre des risques ne répond pas : réessayez dans un instant.");
        }
        if (lu == null || lu.id() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, INTROUVABLE);
        }
        return new Source(OrigineDuPlan.RISQUE, lu.id(), lu.reference(), lu.processusLibelle(),
                lu.codeDuStatut(), lu.codeDeLOption());
    }
}
