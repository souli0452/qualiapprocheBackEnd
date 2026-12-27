package com.qualiapproche.contexte.messagerie;

import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.contexte.pip.service.DecisionsDuCircuitPI;
import com.qualiapproche.contexte.service.DecisionsDuCircuit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RappelsDuCircuitTest {

    private final DecisionsDuCircuit decisions = mock(DecisionsDuCircuit.class);
    private final DecisionsDuCircuitPI decisionsPI = mock(DecisionsDuCircuitPI.class);
    @SuppressWarnings("unchecked")
    private final Dedoublonnage<MessageTraite> dedoublonnage = mock(Dedoublonnage.class);
    private final com.qualiapproche.contexte.service.ActionEnjeuService actions =
            mock(com.qualiapproche.contexte.service.ActionEnjeuService.class);
    private final RappelsDuCircuit rappels = new RappelsDuCircuit(decisions, decisionsPI, actions, dedoublonnage, mock(LecteurDeMessages.class));

    @Test
    @DisplayName("La décision est appliquée une fois, avec ses champs ; une autre famille est écartée")
    void rappel() {
        UUID id = UUID.randomUUID();
        when(dedoublonnage.premiereLivraison("m1")).thenReturn(true, false);
        RappelDuCircuit rappel = RappelDuCircuit.builder().typeRessource("ENJEU").ressourceId(id)
                .contenu(Map.of("etatCode", "A_VALIDER", "decision", "PROPOSER_A_LA_VALIDATION", "fields", Map.of("a", 1))).build();

        rappels.recevoir(rappel, "m1");
        rappels.recevoir(rappel, "m1");
        rappels.recevoir(RappelDuCircuit.builder().typeRessource("RISQUE").ressourceId(id).build(), "m2");

        verify(decisions, times(1)).appliquer(id, "A_VALIDER", "PROPOSER_A_LA_VALIDATION", null, Map.of("a", 1));
    }
}
