package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.ExportRapport;
import com.qualiapproche.planification.enumeration.ModeleRapport;
import com.qualiapproche.planification.enumeration.StatutExport;
import com.qualiapproche.storage.RenduDocument;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Un export demandé : son état, et de quoi télécharger le fichier une fois prêt. */
public record ExportDto(UUID id, UUID processusId, String fenetre, LocalDate dateDebut, LocalDate dateFin, ModeleRapport modele,
                        String modeleLibelle, RenduDocument.Format format, StatutExport statut, String nomFichier,
                        Long tailleOctets, String erreur, String demandeParNom, LocalDateTime demandeLe, LocalDateTime genereLe) {

    public static ExportDto de(ExportRapport e) {
        return new ExportDto(e.getId(), e.getStructureId(), e.getFenetre(), e.getDateDebut(), e.getDateFin(), e.getModele(),
                e.getModele().libelle(), e.getFormat(), e.getStatut(), e.getNomFichier(), e.getTailleOctets(), e.getErreur(),
                e.getDemandeParNom(), e.getCreatedAt(), e.getGenereLe());
    }
}
