package com.qualiapproche.planification.dto;

import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.planification.entities.PropositionRemontee;
import com.qualiapproche.planification.entities.RattachementRemontee;
import com.qualiapproche.planification.enumeration.SourceIdentification;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PropositionRemonteeDto(
        UUID id,
        String reference,
        UUID declarationId,
        UUID nonConformiteId,
        String numeroNc,
        TypeRemontee typeInitial,
        TypeRemontee typeRetenu,
        String intitule,
        String evenementRedouteOuBenefice,
        String cause,
        String consequenceOuGain,
        NiveauPressenti niveauPressenti,
        UUID risqueExistantProcheId,
        String risqueExistantProcheReference,
        String declareParId,
        String declareParNom,
        Instant declareeLe,
        Instant recueLe,
        Instant echeanceQualificationLe,
        StatutRemontee statut,
        boolean horsDelai,
        String qualifieurId,
        String qualifieurNom,
        Instant qualifieeLe,
        String motif,
        UUID elementId,
        String elementReference,
        UUID directionId,
        RisqueSaisie assistantRisque,
        OpportuniteRemonteeSaisie assistantOpportunite,
        List<RattachementRemonteeDto> rattachements) {

    public static PropositionRemonteeDto de(PropositionRemontee p, Instant maintenant,
                                     List<RattachementRemontee> rattachements) {
        return new PropositionRemonteeDto(p.getId(), p.getReference(), p.getDeclarationId(), p.getNonConformiteId(),
                p.getNumeroNc(), p.getTypeInitial(), p.getTypeRetenu(), p.getIntitule(),
                p.getEvenementRedouteOuBenefice(), p.getCause(), p.getConsequenceOuGain(), p.getNiveauPressenti(),
                p.getRisqueExistantProcheId(), p.getRisqueExistantProcheReference(), p.getDeclareParId(),
                p.getDeclareParNom(), p.getDeclareeLe(), p.getRecueLe(), p.getEcheanceQualificationLe(), p.getStatut(),
                p.estHorsDelai(maintenant), p.getQualifieurId(), p.getQualifieurNom(), p.getQualifieeLe(), p.getMotif(),
                p.getElementId(), p.getElementReference(), p.getDirectionId(), assistantRisque(p), assistantOpportunite(p),
                rattachements.stream().map(RattachementRemonteeDto::de).toList());
    }

    private static RisqueSaisie assistantRisque(PropositionRemontee p) {
        return new RisqueSaisie(p.getIntitule(), p.getEvenementRedouteOuBenefice(), null, null,
                SourceIdentification.NON_CONFORMITE, null, null, null, null, null, null, null,
                elements(p.getCause()), elements(p.getConsequenceOuGain()), null, null);
    }

    private static OpportuniteRemonteeSaisie assistantOpportunite(PropositionRemontee p) {
        return new OpportuniteRemonteeSaisie(p.getIntitule(), p.getEvenementRedouteOuBenefice(), p.getCause(),
                p.getConsequenceOuGain(), null, null, null, null, null, null);
    }

    private static List<String> elements(String element) {
        return element == null || element.isBlank() ? List.of() : List.of(element);
    }
}
