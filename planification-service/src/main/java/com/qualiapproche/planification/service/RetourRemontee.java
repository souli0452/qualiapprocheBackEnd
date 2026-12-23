package com.qualiapproche.planification.service;

import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.RemonteeTraitee;
import com.qualiapproche.planification.entities.PropositionRemontee;
import com.qualiapproche.planification.messagerie.MessageSortant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RetourRemontee {

    private final BoiteDEnvoi<MessageSortant> boite;

    public void publier(PropositionRemontee proposition) {
        RemonteeTraitee retour = RemonteeTraitee.builder()
                .declarationId(proposition.getDeclarationId())
                .nonConformiteId(proposition.getNonConformiteId())
                .decision(DecisionRemontee.valueOf(proposition.getStatut().name()))
                .elementId(proposition.getElementId())
                .reference(proposition.getElementReference())
                .typeRetenu(proposition.getTypeRetenu())
                .motif(proposition.getMotif())
                .traiteeLe(proposition.getQualifieeLe())
                .build();
        boite.deposer(AdressesMessagerie.REMONTEES_TRAITEES, AdressesMessagerie.TYPE_REMONTEE_TRAITEE, retour);
    }
}
