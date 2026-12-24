package com.qualiapproche.contexte.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Le tableau de bord de la direction : les indicateurs IND-ENJ-01 à 10 et 15 à 18. Les taux sont des
 * pourcentages, et {@code null} quand il n'y a rien à mesurer : zéro sur zéro n'est ni bon ni mauvais.
 */
public record TableauDirectionDto(long actifs, long internes, long externes, long pertinents, Integer tauxPertinence,
                                  long prioritaires, List<RepartitionDto> parCategorie, long aReevaluer, List<MoisDto> evolution,
                                  Risques risques, Surveillance surveillance, Conformite conformite, Actions actions,
                                  Efficacite efficacite) {

    /** @param disponible faux si le module Risques ne répond pas ; les nombres ne valent alors rien */
    public record Risques(boolean disponible, long risques, long opportunites, Integer tauxSansLien) {
    }

    public record Surveillance(Integer tauxAJour, long relevesRecents) {
    }

    /** @param score la part de ces quatre exigences qui est tenue */
    public record Conformite(boolean climatDeclare, boolean tousJustifies, boolean tousSurveilles, long retardsImportants, int score) {
    }

    public record Actions(long total, long soldees, Integer tauxRealisation, long enRetard, BigDecimal budgetEstime,
                          BigDecimal budgetConsomme) {
    }

    /** Les évaluations des plans sur douze mois. */
    public record Efficacite(long evaluations, long efficaces, Integer taux) {
    }
}
