package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.Libelle;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/** L'écriture des valeurs dans les documents exportés. */
final class Texte {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private Texte() {
    }

    static String de(Object valeur) {
        return switch (valeur) {
            case null -> "";
            case Libelle l -> l.libelle();
            case LocalDate d -> d.format(JOUR);
            case Boolean b -> b ? "Oui" : "Non";
            case BigDecimal m -> m.stripTrailingZeros().toPlainString();
            default -> valeur.toString();
        };
    }

    static String taux(Integer taux) {
        return taux == null ? "Sans objet" : taux + " %";
    }

    /** La part en pourcentage, ou {@code null} si l'ensemble est vide. */
    static Integer part(long partie, long ensemble) {
        return ensemble == 0 ? null : (int) Math.round(100.0 * partie / ensemble);
    }

    static List<String> ligne(Object... valeurs) {
        return Arrays.stream(valeurs).map(Texte::de).toList();
    }
}
