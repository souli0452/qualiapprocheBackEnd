package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

import java.util.Locale;

/** Une couleur d'écran, telle qu'elle part dans le style : {@code #RRGGBB}, rien d'autre. */
final class Couleurs {

    private Couleurs() {
    }

    static String exiger(String couleur) {
        String propre = couleur == null ? "" : couleur.strip().toLowerCase(Locale.ROOT);
        if (!propre.matches("#[0-9a-f]{6}")) {
            throw new BusinessException("La couleur doit s'écrire #RRGGBB (ex : #16a34a).", HttpStatus.BAD_REQUEST);
        }
        return propre;
    }
}
