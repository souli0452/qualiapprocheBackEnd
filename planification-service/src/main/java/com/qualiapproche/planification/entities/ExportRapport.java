package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.ModeleRapport;
import com.qualiapproche.planification.enumeration.StatutExport;
import com.qualiapproche.storage.RenduDocument;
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
import java.util.UUID;

/** Une demande d'export du tableau de bord (UC-07) et le fichier produit, archivé sur le serveur d'objets. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "export_rapport")
public class ExportRapport extends AuditEntity {

    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Column(name = "exercice_id", nullable = false)
    private UUID exerciceId;

    /** La clé de la fenêtre exportée (MOIS:2026-10-01…). */
    @Column(name = "fenetre", nullable = false, length = 30)
    private String fenetre;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "modele", nullable = false, length = 15)
    private ModeleRapport modele;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false, length = 10)
    private RenduDocument.Format format;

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

    /** La raison d'un échec, pour la dire à l'écran. */
    @Column(name = "erreur", columnDefinition = "text")
    private String erreur;

    @Column(name = "genere_le")
    private LocalDateTime genereLe;
}
