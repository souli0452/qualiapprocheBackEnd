package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Le motif d'une modification faite après validation (rapport d'observations, point 3).
 *
 * <p>Il s'exige par réglage : tant que l'écran ne le demande pas, l'imposer refuserait toute
 * modification. À activer avec la version de l'écran qui l'envoie.</p>
 */
@Component
public class MotifDeModification {

    private final boolean obligatoire;

    public MotifDeModification(@Value("${qualisira.audit.motif-obligatoire:false}") boolean obligatoire) {
        this.obligatoire = obligatoire;
    }

    public void exiger(String motif, String quoi) {
        if (obligatoire && (motif == null || motif.isBlank())) {
            throw new BusinessException(quoi + " est déjà validé : dites pourquoi vous le modifiez.", HttpStatus.BAD_REQUEST);
        }
    }
}
