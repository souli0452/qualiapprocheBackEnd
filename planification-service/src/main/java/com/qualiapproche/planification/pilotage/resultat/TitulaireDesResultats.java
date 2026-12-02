package com.qualiapproche.planification.pilotage.resultat;

import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.planification.pilotage.habilitation.PiloteChange;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Les résultats en attente de décision suivent le pilote du processus : à chaque changement de
 * pilote, le circuit reçoit le nouveau titulaire de leurs dossiers.
 *
 * <p>Après la validation de l'habilitation seulement, et sans la bloquer : un pilote qui part doit
 * pouvoir être remplacé même si le circuit est injoignable. Un report manqué se rattrape à la
 * décision — voir {@link ResultatService#valider}.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
class TitulaireDesResultats {

    private final ResultatMesureRepository depot;
    private final CircuitClient circuit;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void surPiloteChange(PiloteChange changement) {
        depot.findAllByDirectionIdAndStructureIdAndStatutInOrderByDateSaisieDesc(changement.directionId(),
                        changement.processusId(), EnumSet.of(StatutResultat.SOUMIS))
                .stream()
                // La rectification que le pilote a demandée revient au responsable qualité, pas au pilote.
                .filter(r -> !r.isDecisionQualite())
                .forEach(r -> designer(r.getId(), changement.piloteId()));
    }

    /** Désigne le titulaire du dossier d'un résultat, au nom du service ; dit seulement si le circuit l'a refusé. */
    boolean designer(UUID resultatId, String titulaireId) {
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                circuit.designerTitulaire(resultatId, titulaireId);
                return null;
            });
            return true;
        } catch (FeignException e) {
            log.warn("Titulaire du résultat {} non reporté dans le circuit : {}", resultatId, e.getMessage());
            return false;
        }
    }
}
