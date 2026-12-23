package com.qualiapproche.contexte.service;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * La ressemblance de deux intitulés, entre 0 et 1 : part des trigrammes du plus court qu'on
 * retrouve dans l'autre. Accents, casse et ponctuation n'y comptent pas.
 *
 * <p>Rapportée à l'ensemble des trigrammes, comme le fait {@code pg_trgm}, la mesure manquait deux
 * intitulés du même sujet dès que l'un était plus détaillé — le cas même que la recette donne en exemple.</p>
 */
final class Similarite {

    /** Au-delà, l'écran signale un doublon possible (RG-ENJ-060). */
    static final double SEUIL = 0.6;

    private Similarite() {
    }

    static double entre(String a, String b) {
        Set<String> premiers = trigrammes(a);
        Set<String> seconds = trigrammes(b);
        if (premiers.isEmpty() || seconds.isEmpty()) {
            return 0;
        }
        long communs = premiers.stream().filter(seconds::contains).count();
        return (double) communs / Math.min(premiers.size(), seconds.size());
    }

    private static Set<String> trigrammes(String texte) {
        Set<String> trigrammes = new HashSet<>();
        String nu = Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        for (String mot : nu.split("[^\\p{L}\\p{N}]+")) {
            if (!mot.isEmpty()) {
                String borde = "  " + mot + " ";
                for (int i = 0; i + 3 <= borde.length(); i++) {
                    trigrammes.add(borde.substring(i, i + 3));
                }
            }
        }
        return trigrammes;
    }
}
