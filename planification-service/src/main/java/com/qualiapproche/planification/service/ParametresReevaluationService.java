package com.qualiapproche.planification.service;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.entities.ParametresReevaluation;
import com.qualiapproche.planification.repository.ParametresReevaluationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Les paramètres de suivi et réévaluation, une ligne par direction, valeurs par défaut de la maquette. */
@Service
@RequiredArgsConstructor
public class ParametresReevaluationService {

    private final ParametresReevaluationRepository depot;

    /** Les paramètres de la direction : ceux en base, sinon les valeurs livrées. */
    @Transactional(readOnly = true)
    public ParametresReevaluation lire() {
        return depot.findByDirectionId(DirectionCourante.exiger()).orElseGet(ParametresReevaluation::new);
    }

    @Transactional
    public ParametresReevaluation enregistrer(ParametresReevaluation saisie) {
        UUID directionId = DirectionCourante.exiger();
        ParametresReevaluation parametres = depot.findByDirectionId(directionId)
                .orElseGet(() -> {
                    ParametresReevaluation nouveaux = new ParametresReevaluation();
                    nouveaux.setDirectionId(directionId);
                    return nouveaux;
                });
        if (saisie != null) {
            parametres.setPeriodeObservationJours(Math.max(0, saisie.getPeriodeObservationJours()));
            parametres.setSeuilReevaluationsSansSucces(Math.max(1, saisie.getSeuilReevaluationsSansSucces()));
        }
        return depot.save(parametres);
    }
}
