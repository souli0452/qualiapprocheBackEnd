package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.repository.WorkflowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Rend au titulaire du dossier la décision sur un résultat de mesure, dans les circuits déjà en
 * base.
 *
 * <p>Le circuit livré des résultats du pilotage réservait sa décision au rôle {@code PILOTE}. Or le
 * pilotage désigne une <b>personne</b> — le pilote nommé du processus, ou le responsable qualité
 * pour une rectification que le pilote a lui-même demandée — et l'inscrit comme titulaire du
 * dossier. Le rôle ouvrait la décision à tout porteur de {@code PILOTE} dans la structure, et la
 * fermait au responsable qualité désigné. Voir
 * {@link WorkflowDataInitializer#circuitResultatMesureParDefaut()}.</p>
 *
 * <p><b>Pourquoi toujours active, et non dans {@link RattrapageDesCircuitsLivres}.</b> Celle-ci ne
 * tourne que sur demande : elle complète des circuits, ce qu'un administrateur a pu défaire
 * volontairement. Ici il ne s'agit pas d'un goût de configuration mais d'une habilitation trop
 * large — la même justification que {@code reserverAuTitulaire} — et la laisser derrière un
 * réglage désactivé par défaut l'aurait laissée ouverte sur toutes les installations en
 * service.</p>
 *
 * <p><b>Ce qui est corrigé, et rien d'autre.</b> Les transitions de l'étape livrée {@value #ETAPE}
 * des circuits {@value #FAMILLE}, et seulement là où elles portent encore la valeur livrée
 * {@code PILOTE} : une
 * habilitation qu'un administrateur a changée depuis l'éditeur — un autre rôle, une autre
 * désignation — n'est pas touchée, ni aucune autre étape. Idempotente : au second démarrage, plus
 * rien ne porte la valeur livrée.</p>
 *
 * <p>Les dossiers en cours suivent dès la décision suivante : leur titulaire est inscrit depuis
 * leur ouverture par le pilotage.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
@Order(115) // après RoleResponsableNormalizer (110), qui a déjà retiré un éventuel préfixe ROLE_
public class RattrapageDesResultatsDeMesure implements CommandLineRunner {

    static final String FAMILLE = "RESULTAT_MESURE";
    static final String ETAPE = "RESULTAT_A_VALIDER";

    /** L'habilitation que le circuit livré portait, et la seule que ce rattrapage remplace. */
    static final String HABILITATION_LIVREE = "PILOTE";

    private final WorkflowRepository workflowRepository;

    @Override
    @Transactional
    public void run(String... args) {
        for (Workflow circuit : workflowRepository.findByResourceType(FAMILLE)) {
            int corrections = 0;
            for (WorkflowStep etape : circuit.getSteps()) {
                if (!ETAPE.equals(etape.getCode())) {
                    continue;
                }
                // L'habilitation de la transition prime sur le rôle de l'étape, qui reste PILOTE :
                // il n'adresse plus que le courriel d'étape, et concorde avec le catalogue partagé.
                for (WorkflowTransition transition : etape.getTransitions()) {
                    if (estLaValeurLivree(transition.getRequiredRole())) {
                        transition.setRequiredRole(WorkflowDataInitializer.HABILITATION_TITULAIRE);
                        corrections++;
                    }
                }
            }
            if (corrections > 0) {
                // Horodatage explicite : la signature du catalogue repose sur la date de
                // modification du circuit, que la seule mise à jour de ses étapes ne touche pas.
                circuit.setUpdateAt(LocalDateTime.now());
                workflowRepository.save(circuit);
                log.info("Circuit « {} » : la décision sur un résultat de mesure revient désormais à son "
                        + "titulaire ({} habilitation(s) {} remplacée(s)).", circuit.getNom(), corrections,
                        HABILITATION_LIVREE);
            }
        }
    }

    private static boolean estLaValeurLivree(String habilitation) {
        return habilitation != null && HABILITATION_LIVREE.equals(habilitation.trim());
    }
}
