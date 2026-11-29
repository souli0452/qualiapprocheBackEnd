package com.qualiapproche.planification.pilotage.reglages;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

/**
 * Les réglages généraux du pilotage d'une direction : le calcul de l'indice, la saisie et
 * l'affichage des alertes. Un seul enregistrement par direction (« ParametrePilotage » du
 * diagramme de classes).
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "reglages_pilotage")
public class ReglagesPilotage extends AuditEntity {

    /** Valeurs livrées, reprises de la maquette. */
    public static final int VERT_PAR_DEFAUT = 75;
    public static final int ORANGE_PAR_DEFAUT = 50;
    public static final int COUVERTURE_PAR_DEFAUT = 50;
    public static final int DELAI_PAR_DEFAUT = 5;
    public static final BigDecimal TENDANCE_PAR_DEFAUT = new BigDecimal("0.50");
    public static final int ALERTES_PAR_DEFAUT = 6;

    /** Indice à partir duquel la jauge est verte. */
    @Column(name = "seuil_indice_vert", nullable = false)
    private int seuilIndiceVert;

    /** Indice à partir duquel la jauge est orange ; en dessous, rouge. */
    @Column(name = "seuil_indice_orange", nullable = false)
    private int seuilIndiceOrange;

    /** Part minimale d'indicateurs mesurés pour publier l'indice ; sinon « mesure partielle ». */
    @Column(name = "couverture_minimale_pct", nullable = false)
    private int couvertureMinimalePct;

    /** Délai de saisie après la fin d'une période, quand l'indicateur n'en fixe pas. */
    @Column(name = "delai_saisie_defaut_jours", nullable = false)
    private int delaiSaisieDefautJours;

    /** Variation, en % de la cible, sous laquelle la tendance est « stable ». */
    @Column(name = "seuil_tendance_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal seuilTendancePct;

    /** Nombre d'alertes affichées au plus sur le tableau de bord. */
    @Column(name = "nb_alertes_max", nullable = false)
    private int nbAlertesMax;

    /** Les réglages livrés avec le module. */
    public static ReglagesPilotage parDefaut() {
        return ReglagesPilotage.builder()
                .seuilIndiceVert(VERT_PAR_DEFAUT)
                .seuilIndiceOrange(ORANGE_PAR_DEFAUT)
                .couvertureMinimalePct(COUVERTURE_PAR_DEFAUT)
                .delaiSaisieDefautJours(DELAI_PAR_DEFAUT)
                .seuilTendancePct(TENDANCE_PAR_DEFAUT)
                .nbAlertesMax(ALERTES_PAR_DEFAUT)
                .build();
    }
}
