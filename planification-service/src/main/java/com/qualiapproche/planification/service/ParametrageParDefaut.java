package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.CelluleMatrice;
import com.qualiapproche.planification.entities.NiveauEchelle;
import com.qualiapproche.planification.entities.NiveauMaitrise;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.RegleDeNiveau;
import com.qualiapproche.planification.enumeration.Acceptabilite;
import com.qualiapproche.planification.enumeration.AxeEchelle;
import com.qualiapproche.planification.enumeration.NiveauCriticite;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * Ce que le module livre quand l'administrateur n'a rien saisi : libellés des échelles, niveaux de
 * maîtrise, décision attendue par niveau, matrice tirée des seuils.
 */
public final class ParametrageParDefaut {

    private static final Map<Integer, List<String>> PROBABILITES = Map.of(
            3, List.of("Peu probable", "Probable", "Très probable"),
            4, List.of("Rare", "Possible", "Probable", "Quasi certain"),
            5, List.of("Rare", "Peu probable", "Possible", "Probable", "Quasi certain"),
            6, List.of("Exceptionnel", "Rare", "Peu probable", "Possible", "Probable", "Quasi certain"));

    private static final Map<Integer, List<String>> GRAVITES = Map.of(
            3, List.of("Mineure", "Significative", "Grave"),
            4, List.of("Mineure", "Modérée", "Majeure", "Catastrophique"),
            5, List.of("Négligeable", "Mineure", "Modérée", "Majeure", "Catastrophique"),
            6, List.of("Négligeable", "Mineure", "Modérée", "Sérieuse", "Majeure", "Catastrophique"));

    private ParametrageParDefaut() {
    }

    /** Les libellés livrés pour ces tailles d'échelle ; « Niveau n » au-delà des tailles nommées. */
    public static List<NiveauEchelle> libelles(int echelleProbabilite, int echelleGravite) {
        List<NiveauEchelle> niveaux = new ArrayList<>();
        niveaux.addAll(axe(AxeEchelle.PROBABILITE, echelleProbabilite, PROBABILITES));
        niveaux.addAll(axe(AxeEchelle.GRAVITE, echelleGravite, GRAVITES));
        return niveaux;
    }

    /** Les libellés livrés pour un axe. */
    public static List<NiveauEchelle> axe(AxeEchelle axe, int taille, Map<Integer, List<String>> noms) {
        List<String> connus = noms.get(taille);
        IntFunction<String> nom = rang -> connus != null ? connus.get(rang - 1) : "Niveau " + rang;
        List<NiveauEchelle> niveaux = new ArrayList<>();
        for (int rang = 1; rang <= taille; rang++) {
            niveaux.add(new NiveauEchelle(axe, rang, nom.apply(rang), null));
        }
        return niveaux;
    }

    /** Les libellés livrés pour un axe de cette taille. */
    public static List<NiveauEchelle> axe(AxeEchelle axe, int taille) {
        return axe(axe, taille, axe == AxeEchelle.PROBABILITE ? PROBABILITES : GRAVITES);
    }

    /** Quatre niveaux de maîtrise, de « inexistante » (0) à « forte » (0,75). */
    public static List<NiveauMaitrise> maitrise() {
        return List.of(
                new NiveauMaitrise(1, "Inexistante", 0),
                new NiveauMaitrise(2, "Faible", 0.25),
                new NiveauMaitrise(3, "Moyenne", 0.5),
                new NiveauMaitrise(4, "Forte", 0.75));
    }

    /** La décision attendue livrée pour chaque niveau. */
    public static List<RegleDeNiveau> reglesDeNiveau() {
        return List.of(NiveauCriticite.values()).stream().map(ParametrageParDefaut::regleDe).toList();
    }

    public static RegleDeNiveau regleDe(NiveauCriticite niveau) {
        return switch (niveau) {
            case FAIBLE -> new RegleDeNiveau(niveau, Acceptabilite.ACCEPTABLE,
                    "Accepter et surveiller à la revue périodique", "Responsable du risque");
            case MODERE -> new RegleDeNiveau(niveau, Acceptabilite.TOLERABLE,
                    "Traiter si le coût est raisonnable, sinon surveiller", "Pilote du processus");
            case ELEVE -> new RegleDeNiveau(niveau, Acceptabilite.INACCEPTABLE,
                    "Traiter en priorité dans le délai fixé", "Direction");
            default -> new RegleDeNiveau(niveau, Acceptabilite.INACCEPTABLE,
                    "Traitement immédiat, arbitrage de la direction", "Direction générale");
        };
    }

    /** La matrice qui reproduit les seuils : point de départ d'une matrice personnalisée. */
    public static List<CelluleMatrice> matriceDesSeuils(ReglagesRisques reglages) {
        List<CelluleMatrice> cellules = new ArrayList<>();
        for (int p = 1; p <= reglages.getEchelleProbabilite(); p++) {
            for (int g = 1; g <= reglages.getEchelleGravite(); g++) {
                cellules.add(new CelluleMatrice(p, g, reglages.niveau(p * g)));
            }
        }
        return cellules;
    }

    /**
     * Ramène un rang d'une échelle sur une autre, en gardant sa position relative (§16.1 du
     * document 1) : 4 sur 5 devient 3 sur 3 ; les bornes restent les bornes.
     */
    public static int projeter(int rang, int ancienne, int nouvelle) {
        if (ancienne == nouvelle || ancienne <= 1) {
            return Math.min(Math.max(rang, 1), nouvelle);
        }
        long projete = Math.round(1 + (rang - 1) * (nouvelle - 1) / (double) (ancienne - 1));
        return (int) Math.min(Math.max(projete, 1), nouvelle);
    }
}
