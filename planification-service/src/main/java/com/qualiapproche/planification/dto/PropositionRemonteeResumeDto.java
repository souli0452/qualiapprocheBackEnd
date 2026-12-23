package com.qualiapproche.planification.dto;

import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.planification.entities.PropositionRemontee;

import java.time.Instant;
import java.util.UUID;

public record PropositionRemonteeResumeDto(
        UUID id,
        String reference,
        UUID declarationId,
        UUID nonConformiteId,
        String numeroNc,
        TypeRemontee typeInitial,
        TypeRemontee typeRetenu,
        String intitule,
        NiveauPressenti niveauPressenti,
        StatutRemontee statut,
        Instant declareeLe,
        Instant recueLe,
        Instant echeanceQualificationLe,
        boolean horsDelai,
        UUID elementId,
        String elementReference) {

    public static PropositionRemonteeResumeDto de(PropositionRemontee proposition, Instant maintenant) {
        return new PropositionRemonteeResumeDto(proposition.getId(), proposition.getReference(),
                proposition.getDeclarationId(), proposition.getNonConformiteId(), proposition.getNumeroNc(),
                proposition.getTypeInitial(), proposition.getTypeRetenu(), proposition.getIntitule(),
                proposition.getNiveauPressenti(), proposition.getStatut(), proposition.getDeclareeLe(),
                proposition.getRecueLe(), proposition.getEcheanceQualificationLe(), proposition.estHorsDelai(maintenant),
                proposition.getElementId(), proposition.getElementReference());
    }
}
