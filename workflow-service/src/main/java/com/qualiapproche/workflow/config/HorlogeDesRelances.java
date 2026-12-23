package com.qualiapproche.workflow.config;

import com.qualiapproche.common.utils.ClesReglages;
import com.qualiapproche.common.utils.EcheanceQuotidienne;
import com.qualiapproche.common.utils.FormatsDesReglages;
import com.qualiapproche.workflow.service.ReglagesOrganisation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;

/**
 * Déclenche les relances à l'heure réglée par l'organisation, sans redémarrage quand elle change.
 *
 * <p>Activation, heure et fuseau se lisent dans les réglages de l'organisation ; ce qui n'y est pas
 * renseigné vient de la configuration du service. Les réglages sont gardés en mémoire quelques
 * minutes : l'horloge n'interroge pas le référentiel à chaque battement.</p>
 */
@Component
public class HorlogeDesRelances {

    private final PlanificateurRelancesWorkflow planificateur;
    private final ReglagesOrganisation reglages;
    private final boolean actifParDefaut;
    private final ZoneId fuseauParDefaut;
    private final EcheanceQuotidienne echeance;

    public HorlogeDesRelances(PlanificateurRelancesWorkflow planificateur,
                              ReglagesOrganisation reglages,
                              @Value("${workflow.relances.actif:true}") boolean actifParDefaut,
                              @Value("${workflow.relances.cron:0 15 6 * * *}") String cronParDefaut,
                              @Value("${workflow.relances.fuseau:Africa/Ouagadougou}") String fuseauParDefaut) {
        this.planificateur = planificateur;
        this.reglages = reglages;
        this.actifParDefaut = actifParDefaut;
        this.fuseauParDefaut = ZoneId.of(fuseauParDefaut);
        this.echeance = new EcheanceQuotidienne(cronParDefaut, Instant.now());
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT30S")
    public void battre() {
        battre(Instant.now());
    }

    void battre(Instant maintenant) {
        ZoneId fuseau = FormatsDesReglages.fuseau(reglages.valeur(ClesReglages.WORKFLOW_RELANCES_FUSEAU))
                .orElse(fuseauParDefaut);
        // L'échéance est interrogée même relances coupées : les rallumer à midi ne doit pas faire
        // partir celle du matin.
        boolean due = echeance.estDue(reglages.valeur(ClesReglages.WORKFLOW_RELANCES_HEURE), fuseau, maintenant);
        boolean actif = FormatsDesReglages.ouiOuNon(reglages.valeur(ClesReglages.WORKFLOW_RELANCES_ACTIF))
                .orElse(actifParDefaut);
        if (due && actif) {
            planificateur.relancerLesEtapesEnRetard();
        }
    }
}
