package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.MotifFin;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Une personne nommée pilote ou copilote d'un processus (UC-20).
 *
 * <p>Ne se supprime pas : elle se clôt, et reste dans l'historique — qui pilotait quand. En cours
 * tant qu'elle n'a pas de date de fin. Le nom et le courriel sont relevés à la nomination, pour
 * l'affichage et les notifications sans interroger l'annuaire à chaque fois.</p>
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "habilitation_processus")
public class HabilitationProcessus extends AuditEntity {

    @Column(name = "utilisateur_id", nullable = false)
    private String utilisateurId;

    @Column(name = "utilisateur_nom")
    private String utilisateurNom;

    @Column(name = "utilisateur_email")
    private String utilisateurEmail;

    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Column(name = "structure_libelle")
    private String structureLibelle;

    /** PILOTE ou COPILOTE ; CONSULTATION n'est pas une habilitation. */
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 10)
    private RoleSurLeProcessus role;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    /** Exclue : l'habilitation ne vaut plus ce jour-là. Vide : en cours. */
    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "motif_fin", length = 15)
    private MotifFin motifFin;

    /** Deux gestes simultanés sur la même nomination (clôture, remplacement) ne s'écrasent pas l'un l'autre. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public boolean enCours() {
        return dateFin == null;
    }

    /** Clôt l'habilitation à la date donnée. */
    public void clore(LocalDate le, MotifFin motif) {
        this.dateFin = le;
        this.motifFin = motif;
    }
}
