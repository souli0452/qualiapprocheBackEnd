package com.qualiapproche.contexte.pip.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.pip.enumeration.QuadrantMendelow;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.enumeration.TypePartie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

@Entity
@Table(name = "pip_partie_interessee",
        indexes = {
                @Index(name = "idx_pi_direction", columnList = "direction_id"),
                @Index(name = "idx_pi_statut",    columnList = "statut"),
                @Index(name = "idx_pi_reference",  columnList = "reference", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class PartieInteressee extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false, unique = true)
    private String reference;

    @Column(name = "denomination", length = 200, nullable = false)
    private String denomination;

    @Column(name = "acronyme", length = 20)
    private String acronyme;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_partie", length = 20, nullable = false)
    private TypePartie typePartie;

    @Column(name = "secteur_activite", length = 100)
    private String secteurActivite;

    @Column(name = "pays", length = 80)
    private String pays;

    @Column(name = "site_web", length = 255)
    private String siteWeb;

    /** Coordonnées masquées si confidentiel = true et appelant sans PI_CONFIDENTIAL */
    @Column(name = "coordonnees", length = 500)
    private String coordonnees;

    /** Interlocuteur principal — masqué si confidentiel */
    @Column(name = "interlocuteur", length = 200)
    private String interlocuteur;

    @Column(name = "confidentiel", nullable = false)
    private boolean confidentiel;

    @Column(name = "note_influence")
    private Integer noteInfluence;

    @Column(name = "note_interet")
    private Integer noteInteret;

    @Enumerated(EnumType.STRING)
    @Column(name = "quadrant_mendelow", length = 30)
    private QuadrantMendelow quadrantMendelow;

    @Column(name = "score_pertinence")
    private Integer scorePertinence;

    @Column(name = "pertinente_de_droit", nullable = false)
    private boolean pertinenteDeDroit;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 20, nullable = false)
    private StatutPI statut;

    @Column(name = "date_prochaine_revue")
    private LocalDate dateProchainerRevue;

    @Column(name = "motif_rejet", length = 500)
    private String motifRejet;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public void mettreAJourQuadrant() {
        if (noteInfluence != null && noteInteret != null) {
            this.quadrantMendelow = QuadrantMendelow.calculer(noteInfluence, noteInteret);
        }
    }

    public boolean peutEtreModifiee() {
        return statut != null && statut.modifiable();
    }

    public void qualifier(int scorePertinence, boolean pertinenteDeDroit, QuadrantMendelow quadrant) {
        this.scorePertinence = scorePertinence;
        this.pertinenteDeDroit = pertinenteDeDroit;
        this.quadrantMendelow = quadrant;
        this.statut = pertinenteDeDroit || scorePertinence >= 50 ? StatutPI.QUALIFIEE : StatutPI.A_QUALIFIER;
    }
}
