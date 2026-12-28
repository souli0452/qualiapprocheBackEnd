package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.DomaineExigence;
import com.qualiapproche.contexte.pip.enumeration.PrioriteExigence;
import com.qualiapproche.contexte.pip.enumeration.TypeExigence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ExigenceCreationSaisie(
        @NotNull UUID partieInteresseeId,
        @NotBlank @Size(max = 300) String libelle,
        String description,
        @NotNull TypeExigence type,
        DomaineExigence domaine,
        @Size(max = 300) String referenceTexte,
        LocalDate dateEcheance,
        PrioriteExigence priorite,
        String observations,
        // La personne qui répond de l'exigence et reçoit ses rappels ; à défaut, celle de la partie intéressée.
        UUID responsableExigenceId) { }
