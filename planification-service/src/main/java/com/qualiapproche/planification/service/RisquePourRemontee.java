package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.dto.ReouvertureSaisie;
import com.qualiapproche.planification.dto.RisqueDto;
import com.qualiapproche.planification.dto.RisqueSaisie;
import com.qualiapproche.planification.entities.PropositionRemontee;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import com.qualiapproche.planification.enumeration.StatutRisque;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class RisquePourRemontee {

    private final RisqueService risques;

    public RisqueDto preparer(PropositionRemontee proposition, RisqueSaisie saisie, UUID risqueId) {
        RisqueSaisie completee = completer(proposition, saisie);
        return risqueId == null ? risques.creer(completee) : risques.modifier(risqueId, completee);
    }

    public RisqueDto rattacher(UUID risqueId, String motif) {
        RisqueDto risque = risques.lire(risqueId);
        String statut = risque.statut().code();
        if (StatutRisque.CLOS.name().equals(statut) || StatutRisque.REJETE.name().equals(statut)) {
            throw new BusinessException("Une NC ne peut pas être rattachée à un risque clos ou rejeté.",
                    HttpStatus.CONFLICT);
        }
        if (StatutRisque.SOUS_SURVEILLANCE.name().equals(statut)) {
            String raison = motif == null || motif.isBlank() ? "NC rattachée : réévaluation requise" : motif.strip();
            return risques.rouvrir(risqueId, new ReouvertureSaisie(raison));
        }
        return risque;
    }

    private static RisqueSaisie completer(PropositionRemontee proposition, RisqueSaisie saisie) {
        if (saisie == null) {
            throw new BusinessException("La fiche risque préremplie est obligatoire.", HttpStatus.BAD_REQUEST);
        }
        return new RisqueSaisie(saisie.intitule(), saisie.evenementRedoute(), saisie.processusId(), saisie.categorieId(),
                SourceIdentification.NON_CONFORMITE, saisie.responsableId(), saisie.responsableNom(), saisie.piloteId(),
                saisie.piloteNom(), saisie.activite(), saisie.perimetreId(), saisie.objectifsImpactes(),
                avec(saisie.causes(), proposition.getCause()),
                avec(saisie.consequences(), proposition.getConsequenceOuGain()), saisie.optionTraitement(),
                saisie.justificationTraitement());
    }

    private static List<String> avec(List<String> elements, String ajout) {
        List<String> complets = elements == null ? new ArrayList<>() : new ArrayList<>(elements);
        if (ajout != null && !ajout.isBlank() && complets.stream().noneMatch(ajout.strip()::equals)) {
            complets.add(ajout.strip());
        }
        return List.copyOf(complets);
    }
}
