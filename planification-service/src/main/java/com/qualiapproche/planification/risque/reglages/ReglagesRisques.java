package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.risque.NiveauCriticite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Les réglages du module Risques d'une direction : l'échelle de cotation, les seuils de niveau,
 * l'appétence et les délais. Un seul enregistrement par direction (réponse C14).
 *
 * <p>Le score d'un risque est probabilité × gravité. Son niveau se lit sur les seuils :
 * Faible en dessous de {@link #seuilModere}, Modéré jusqu'à {@link #seuilEleve} exclu, Élevé
 * jusqu'à {@link #seuilCritique} exclu, Critique au-delà. Le risque est hors appétence quand son
 * score dépasse {@link #seuilAppetence} (réponse n° 6).</p>
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "reglages_risques")
public class ReglagesRisques extends AuditEntity {

    /** Valeurs livrées : une matrice 5 × 5, où Élevé et Critique dépassent l'appétence. */
    public static final int ECHELLE_PAR_DEFAUT = 5;
    public static final int MODERE_PAR_DEFAUT = 5;
    public static final int ELEVE_PAR_DEFAUT = 10;
    public static final int CRITIQUE_PAR_DEFAUT = 15;
    public static final int APPETENCE_PAR_DEFAUT = 9;

    /** Nombre de niveaux de la probabilité et de la gravité (de 1 à l'échelle). */
    @Column(name = "echelle", nullable = false)
    private int echelle;

    /** Score à partir duquel le risque est Modéré. */
    @Column(name = "seuil_modere", nullable = false)
    private int seuilModere;

    /** Score à partir duquel le risque est Élevé. */
    @Column(name = "seuil_eleve", nullable = false)
    private int seuilEleve;

    /** Score à partir duquel le risque est Critique. */
    @Column(name = "seuil_critique", nullable = false)
    private int seuilCritique;

    /** Score le plus haut que la direction accepte ; au-delà, le risque est hors appétence. */
    @Column(name = "seuil_appetence", nullable = false)
    private int seuilAppetence;

    /** L'arbitrage de la direction : obligatoire (défaut) ou désactivé pour une petite structure. */
    @Column(name = "arbitrage_direction", nullable = false)
    private boolean arbitrageDirection;

    /** Délai de traitement par niveau (réponse n° 7) ; un risque Faible n'en a pas. */
    @Column(name = "delai_traitement_critique_jours", nullable = false)
    private int delaiTraitementCritiqueJours;

    @Column(name = "delai_traitement_eleve_jours", nullable = false)
    private int delaiTraitementEleveJours;

    @Column(name = "delai_traitement_modere_jours", nullable = false)
    private int delaiTraitementModereJours;

    /** Périodicité de revue d'un risque sous surveillance, par niveau (réponse n° 7). */
    @Column(name = "revue_critique_mois", nullable = false)
    private int revueCritiqueMois;

    @Column(name = "revue_eleve_mois", nullable = false)
    private int revueEleveMois;

    @Column(name = "revue_modere_mois", nullable = false)
    private int revueModereMois;

    @Column(name = "revue_faible_mois", nullable = false)
    private int revueFaibleMois;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Les réglages livrés avec le module. */
    public static ReglagesRisques parDefaut() {
        return ReglagesRisques.builder()
                .echelle(ECHELLE_PAR_DEFAUT)
                .seuilModere(MODERE_PAR_DEFAUT)
                .seuilEleve(ELEVE_PAR_DEFAUT)
                .seuilCritique(CRITIQUE_PAR_DEFAUT)
                .seuilAppetence(APPETENCE_PAR_DEFAUT)
                .arbitrageDirection(true)
                .delaiTraitementCritiqueJours(30)
                .delaiTraitementEleveJours(60)
                .delaiTraitementModereJours(90)
                .revueCritiqueMois(3)
                .revueEleveMois(6)
                .revueModereMois(12)
                .revueFaibleMois(12)
                .build();
    }

    /** Le niveau d'un score. */
    public NiveauCriticite niveau(int score) {
        if (score >= seuilCritique) {
            return NiveauCriticite.CRITIQUE;
        }
        if (score >= seuilEleve) {
            return NiveauCriticite.ELEVE;
        }
        if (score >= seuilModere) {
            return NiveauCriticite.MODERE;
        }
        return NiveauCriticite.FAIBLE;
    }

    /** La périodicité de revue d'un risque sous surveillance de ce niveau. */
    public int revueMois(NiveauCriticite niveau) {
        return switch (niveau) {
            case CRITIQUE -> revueCritiqueMois;
            case ELEVE -> revueEleveMois;
            case MODERE -> revueModereMois;
            default -> revueFaibleMois;
        };
    }

    /** Le score dépasse-t-il ce que la direction accepte ? */
    public boolean horsAppetence(int score) {
        return score > seuilAppetence;
    }
}
