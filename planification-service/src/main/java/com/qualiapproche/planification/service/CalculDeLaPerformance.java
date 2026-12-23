package com.qualiapproche.planification.service;

import com.qualiapproche.planification.enumeration.SensPerformance;
import com.qualiapproche.planification.enumeration.Tendance;
import com.qualiapproche.planification.utils.CodesPilotage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Le calcul de la performance (chapitre 13 du diagramme de classes), sans base ni Spring : la
 * série d'un indicateur, puis l'état d'un objectif ou d'un processus à partir des statuts.
 */
public final class CalculDeLaPerformance {

    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    /** Ce que vaut un statut : ses points, sa prise en compte dans l'indice, son rang de gravité. */
    public record Niveau(int points, boolean inclusDansIndice, int rangGravite) {
    }

    /** Les valeurs livrées, quand la direction n'a pas (encore) les siennes. */
    public static final Map<String, Niveau> NIVEAUX_PAR_DEFAUT = Map.of(
            CodesPilotage.ATTEINT, new Niveau(100, true, 1),
            CodesPilotage.VIGILANCE, new Niveau(50, true, 2),
            CodesPilotage.NON_ATTEINT, new Niveau(0, true, 3),
            CodesPilotage.NON_RENSEIGNE, new Niveau(0, false, 0));

    /** Le calcul d'une valeur validée, dans sa série. */
    public record Evaluation(String statut, BigDecimal ecart, BigDecimal tauxAtteinte, Tendance tendance,
                             int periodesSousSeuil, int degradationsConsecutives) {
    }

    /** Ce qu'un indicateur apporte à un objectif ou à un processus : son poids et son statut. */
    public record Contribution(int poids, String statut) {
    }

    /**
     * L'état d'un ensemble d'indicateurs.
     *
     * @param statut le pire statut parmi les indicateurs mesurés ; NON_RENSEIGNE s'il n'y en a aucun
     * @param score  Σ(poids × points) / Σ poids sur les indicateurs mesurés, ou {@code null}
     */
    public record Agregat(String statut, BigDecimal score, int nbMesures, int nbAttendus, int nbAtteints,
                          boolean mesurePartielle) {

        /** Part des indicateurs attendus qui sont mesurés, en %. */
        public BigDecimal couverture() {
            return nbAttendus == 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(nbMesures).multiply(CENT).divide(BigDecimal.valueOf(nbAttendus), 1, RoundingMode.HALF_UP);
        }

        /** L'indice publié : le score, sauf couverture insuffisante (« mesure partielle »). */
        public BigDecimal indice(int couvertureMinimalePct) {
            return score == null || couverture().compareTo(BigDecimal.valueOf(couvertureMinimalePct)) < 0 ? null : score;
        }
    }

    private CalculDeLaPerformance() {
    }

    /**
     * La série des valeurs validées d'un indicateur, de la plus ancienne à la plus récente.
     *
     * <p>La tendance compare à la valeur validée précédente : STABLE si l'écart reste sous
     * {@code seuilTendancePct} % de la cible. Une dégradation est un mouvement dans le mauvais sens ;
     * une période au-delà du seuil critique est « non atteinte ». Les deux compteurs repartent à zéro
     * dès que la série s'interrompt.</p>
     */
    public static List<Evaluation> evaluerSerie(List<BigDecimal> valeurs, BigDecimal cible, BigDecimal seuilCritique,
                                                SensPerformance sens, BigDecimal seuilTendancePct) {
        List<Evaluation> evaluations = new ArrayList<>();
        BigDecimal tolerance = cible.abs().multiply(seuilTendancePct).divide(CENT, 6, RoundingMode.HALF_UP);
        BigDecimal precedente = null;
        int sousSeuil = 0;
        int degradations = 0;
        for (BigDecimal valeur : valeurs) {
            String statut = RegleDeCalcul.statut(valeur, cible, seuilCritique, sens);
            sousSeuil = CodesPilotage.NON_ATTEINT.equals(statut) ? sousSeuil + 1 : 0;
            Tendance tendance = null;
            if (precedente != null) {
                BigDecimal mouvement = valeur.subtract(precedente);
                tendance = mouvement.abs().compareTo(tolerance) < 0 || mouvement.signum() == 0 ? Tendance.STABLE
                        : mouvement.signum() > 0 ? Tendance.HAUSSE : Tendance.BAISSE;
            }
            degradations = estUneDegradation(tendance, sens) ? degradations + 1 : 0;
            evaluations.add(new Evaluation(statut, RegleDeCalcul.ecart(valeur, cible),
                    RegleDeCalcul.tauxAtteinte(valeur, cible, sens), tendance, sousSeuil, degradations));
            precedente = valeur;
        }
        return evaluations;
    }

    /** La tendance est-elle une progression, selon le sens de l'indicateur ? {@code null} sans tendance. */
    public static Boolean estUneProgression(Tendance tendance, SensPerformance sens) {
        if (tendance == null) {
            return null;
        }
        if (tendance == Tendance.STABLE) {
            return Boolean.FALSE;
        }
        return (tendance == Tendance.HAUSSE) == (sens == SensPerformance.MAXIMISER);
    }

    private static boolean estUneDegradation(Tendance tendance, SensPerformance sens) {
        return tendance != null && tendance != Tendance.STABLE && Boolean.FALSE.equals(estUneProgression(tendance, sens));
    }

    /** L'état d'un objectif ou d'un processus à partir de ses indicateurs attendus. */
    public static Agregat agreger(List<Contribution> contributions, Map<String, Niveau> niveaux) {
        long sommePoids = 0;
        long sommePonderee = 0;
        int mesures = 0;
        int atteints = 0;
        boolean partielle = false;
        String pire = null;
        int rangDuPire = Integer.MIN_VALUE;
        for (Contribution c : contributions) {
            Niveau niveau = niveaux.getOrDefault(c.statut(), NIVEAUX_PAR_DEFAUT.get(c.statut()));
            if (niveau == null || !niveau.inclusDansIndice()) {
                partielle = true;
                continue;
            }
            mesures++;
            if (CodesPilotage.ATTEINT.equals(c.statut())) {
                atteints++;
            }
            sommePoids += c.poids();
            sommePonderee += (long) c.poids() * niveau.points();
            if (niveau.rangGravite() > rangDuPire) {
                rangDuPire = niveau.rangGravite();
                pire = c.statut();
            }
        }
        BigDecimal score = sommePoids == 0 ? null
                : BigDecimal.valueOf(sommePonderee).divide(BigDecimal.valueOf(sommePoids), 1, RoundingMode.HALF_UP);
        return new Agregat(pire == null ? CodesPilotage.NON_RENSEIGNE : pire, score, mesures, contributions.size(),
                atteints, partielle);
    }
}
