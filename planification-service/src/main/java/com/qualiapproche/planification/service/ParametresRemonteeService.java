package com.qualiapproche.planification.service;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.entities.ParametresRemontee;
import com.qualiapproche.planification.repository.ParametresRemonteeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Les paramètres de réception des remontées NC, une ligne par direction, valeurs livrées par défaut. */
@Service
@RequiredArgsConstructor
public class ParametresRemonteeService {

    private final ParametresRemonteeRepository depot;

    /** Les paramètres de la direction : ceux en base, sinon les valeurs livrées. */
    @Transactional(readOnly = true)
    public ParametresRemontee lire() {
        return depot.findByDirectionId(DirectionCourante.exiger()).orElseGet(ParametresRemontee::new);
    }

    /** Les paramètres d'une direction, pour le traitement d'un message reçu (sans jeton). */
    @Transactional(readOnly = true)
    public ParametresRemontee lire(UUID directionId) {
        return depot.findByDirectionId(directionId).orElseGet(ParametresRemontee::new);
    }

    @Transactional
    public ParametresRemontee enregistrer(ParametresRemontee saisie) {
        UUID directionId = DirectionCourante.exiger();
        ParametresRemontee parametres = depot.findByDirectionId(directionId)
                .orElseGet(() -> {
                    ParametresRemontee nouveaux = new ParametresRemontee();
                    nouveaux.setDirectionId(directionId);
                    return nouveaux;
                });
        if (saisie != null) {
            parametres.setEtapeQuestion(saisie.getEtapeQuestion());
            parametres.setReponseObligatoire(saisie.isReponseObligatoire());
            parametres.setRenvoyerDecisionNc(saisie.isRenvoyerDecisionNc());
            parametres.setQualifieur(saisie.getQualifieur());
            parametres.setDelaiQualificationJours(Math.max(0, saisie.getDelaiQualificationJours()));
            parametres.setSourceAudit(saisie.isSourceAudit());
            parametres.setSourceReclamation(saisie.isSourceReclamation());
        }
        return depot.save(parametres);
    }
}
