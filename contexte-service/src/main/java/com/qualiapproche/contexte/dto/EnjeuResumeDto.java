package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Une ligne du registre. */
public record EnjeuResumeDto(UUID id, String reference, String intitule, TypeEnjeu type, CategorieDto categorie,
                             SensInfluence sens, NiveauPertinence niveauPertinence, BigDecimal score, Priorite priorite,
                             StatutEnjeu statut, String statutLibelle, boolean archive, boolean confidentiel, Boolean lieClimat,
                             List<StructureConcernee> processus, String responsableId, String responsableNom,
                             LocalDate dateProchaineRevue, boolean revueEnRetard) {

    public static EnjeuResumeDto de(Enjeu e, Map<UUID, Categorie> categories) {
        return new EnjeuResumeDto(e.getId(), e.getReference(), e.getIntitule(), e.getType(),
                CategorieDto.de(categories.get(e.getCategorieId())), e.getSens(), e.getNiveauPertinence(), e.getScore(),
                e.getPriorite(), e.getStatut(), e.getStatut().libelle(), e.isArchive(), e.isConfidentiel(), e.getLieClimat(),
                List.copyOf(e.getProcessus()), e.getResponsableId(), e.getResponsableNom(), e.getDateProchaineRevue(),
                enRetard(e));
    }

    public static boolean enRetard(Enjeu e) {
        return !e.isArchive() && e.getDateProchaineRevue() != null && e.getDateProchaineRevue().isBefore(LocalDate.now());
    }
}
