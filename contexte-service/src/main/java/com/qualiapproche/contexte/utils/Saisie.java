package com.qualiapproche.contexte.utils;

import com.qualiapproche.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

/** Les contrôles de saisie communs aux formulaires du module. */
public final class Saisie {

    private Saisie() {
    }

    /** Le texte débarrassé de ses blancs, ou {@code null} s'il n'en reste rien. */
    public static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    public static String borne(String valeur, int maximum, String champ) {
        String texte = texte(valeur);
        if (texte != null && texte.length() > maximum) {
            throw refus(champ + " tient en " + maximum + " caractères.");
        }
        return texte;
    }

    public static String obligatoire(String valeur, int maximum, String champ) {
        String texte = borne(valeur, maximum, champ);
        if (texte == null) {
            throw refus(champ + " est obligatoire.");
        }
        return texte;
    }

    /** Un texte d'une longueur minimale : une justification d'un mot n'en est pas une. */
    public static String motive(String valeur, int minimum, String champ) {
        String texte = texte(valeur);
        if (texte == null || texte.length() < minimum) {
            throw refus(champ + " doit compter au moins " + minimum + " caractères.");
        }
        return texte;
    }

    public static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }

    public static BusinessException conflit(String message) {
        return new BusinessException(message, HttpStatus.CONFLICT);
    }

    public static BusinessException introuvable(String message) {
        return new BusinessException(message, HttpStatus.NOT_FOUND);
    }
}
