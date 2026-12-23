package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.FormatRapport;
import com.qualiapproche.planification.enumeration.StatutExport;
import com.qualiapproche.planification.enumeration.TypeRapport;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Un rapport édité (UC-19 à UC-21) : la demande, ses filtres en clair, et le fichier produit,
 * horodaté et archivé sur le serveur d'objets. Un échec reste visible avec sa raison.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "rapport_risques")
public class RapportRisques extends AuditEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "rapport", nullable = false, length = 30)
    private TypeRapport rapport;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false, length = 10)
    private FormatRapport format;

    /** Les filtres appliqués, en clair, comme l'en-tête du document les affiche. */
    @Column(name = "filtres", columnDefinition = "text")
    private String filtres;

    @Column(name = "periode_debut")
    private LocalDate periodeDebut;

    @Column(name = "periode_fin")
    private LocalDate periodeFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 10)
    private StatutExport statut;

    @Column(name = "demande_par_id", nullable = false)
    private String demandeParId;

    @Column(name = "demande_par_nom")
    private String demandeParNom;

    @Column(name = "nom_fichier")
    private String nomFichier;

    @Column(name = "cle_minio", length = 500)
    private String cleMinio;

    @Column(name = "taille_octets")
    private Long tailleOctets;

    @Column(name = "erreur", columnDefinition = "text")
    private String erreur;

    @Column(name = "genere_le")
    private LocalDateTime genereLe;
}
