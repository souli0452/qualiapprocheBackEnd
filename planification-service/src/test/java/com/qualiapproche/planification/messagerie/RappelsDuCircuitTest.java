package com.qualiapproche.planification.messagerie;

import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.planification.service.ActionOpportuniteService;
import com.qualiapproche.planification.service.ActionRisqueService;
import com.qualiapproche.planification.service.OpportuniteService;
import com.qualiapproche.planification.service.ResultatService;
import com.qualiapproche.planification.service.RisqueService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les rappels du circuit : la décision sur un résultat, appliquée une fois, et rien d'autre. */
class RappelsDuCircuitTest {

    @SuppressWarnings("unchecked")
    private final Dedoublonnage<MessageTraite> dedoublonnage = mock(Dedoublonnage.class);
    private final ResultatService resultats = mock(ResultatService.class);
    private final RisqueService risques = mock(RisqueService.class);
    private final OpportuniteService opportunites = mock(OpportuniteService.class);
    private final ActionRisqueService actionsDeRisque = mock(ActionRisqueService.class);
    private final ActionOpportuniteService actionsDOpportunite = mock(ActionOpportuniteService.class);
    private final RappelsDuCircuit rappels =
            new RappelsDuCircuit(resultats, risques, opportunites, actionsDeRisque, actionsDOpportunite, dedoublonnage,
                    mock(LecteurDeMessages.class));

    private static RappelDuCircuit rappel(String type, UUID id, String issue, String commentaire) {
        RappelDuCircuit rappel = new RappelDuCircuit();
        rappel.setTypeRessource(type);
        rappel.setRessourceId(id);
        rappel.setAuteurId("pilote-1");
        rappel.setAuteurNom("Awa Ouédraogo");
        rappel.setContenu(commentaire == null ? Map.of("status", issue) : Map.of("status", issue, "comments", commentaire));
        return rappel;
    }

    @Test
    @DisplayName("Un rejet décidé dans le circuit est transmis avec son motif et son auteur")
    void rejet_transmis() {
        UUID id = UUID.randomUUID();
        when(dedoublonnage.premiereLivraison("m1")).thenReturn(true);

        rappels.recevoir(rappel("RESULTAT_MESURE", id, "REJECTED", "Valeur à recouper"), "m1");

        verify(resultats).surDecisionDuCircuit(id, "REJECTED", "Valeur à recouper", "pilote-1", "Awa Ouédraogo");
    }

    @Test
    @DisplayName("Un rappel relivré, ou d'une autre famille, est sans effet")
    void relivraison_ou_autre_famille() {
        UUID id = UUID.randomUUID();
        when(dedoublonnage.premiereLivraison("m2")).thenReturn(false);
        rappels.recevoir(rappel("RESULTAT_MESURE", id, "APPROVED", null), "m2");

        rappels.recevoir(rappel("DOCUMENT", id, "APPROVED", null), "m3");

        verify(resultats, never()).surDecisionDuCircuit(any(), anyString(), any(), any(), any());
        verify(risques, never()).surDecisionDuCircuit(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Une décision sur un risque part au registre, avec l'étape et la décision du moteur")
    void decision_sur_un_risque() {
        UUID id = UUID.randomUUID();
        when(dedoublonnage.premiereLivraison("m4")).thenReturn(true);
        RappelDuCircuit rappel = rappel("RISQUE", id, "IN_PROGRESS", "Cotation revue");
        rappel.setContenu(Map.of("status", "IN_PROGRESS", "etatCode", "RISQUE_VALIDATION",
                "decision", "VALIDER", "comments", "Cotation revue"));

        rappels.recevoir(rappel, "m4");

        verify(risques).surDecisionDuCircuit(id, "IN_PROGRESS", "RISQUE_VALIDATION", "VALIDER", "Cotation revue",
                Map.of());
        verify(resultats, never()).surDecisionDuCircuit(any(), anyString(), any(), any(), any());
    }

    @Test
    @DisplayName("Une décision sur une opportunité part au registre avec les champs saisis sur la transition")
    void decision_sur_une_opportunite() {
        UUID id = UUID.randomUUID();
        when(dedoublonnage.premiereLivraison("m5")).thenReturn(true);
        RappelDuCircuit rappel = rappel("OPPORTUNITE", id, "EN_COURS", null);
        rappel.setContenu(Map.of("status", "EN_COURS", "etatCode", "EN_CONCRETISATION", "decision", "RETENIR",
                "fields", Map.of("strategie", "EXPLOITER")));

        rappels.recevoir(rappel, "m5");

        verify(opportunites).surDecisionDuCircuit(id, "EN_COURS", "EN_CONCRETISATION", "RETENIR", null,
                Map.of("strategie", "EXPLOITER"));
        verify(risques, never()).surDecisionDuCircuit(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Les décisions sur une action vont au service de sa famille, pas au dossier")
    void actions_du_registre() {
        UUID id = UUID.randomUUID();
        when(dedoublonnage.premiereLivraison(org.mockito.ArgumentMatchers.anyString())).thenReturn(true);

        rappels.recevoir(rappel("ACTION_RISQUE", id, "APPROVED", "Vu"), "a1");
        rappels.recevoir(rappel("ACTION_OPPORTUNITE", id, "APPROVED", null), "a2");

        verify(actionsDeRisque).surDecision(id, null, null, "Vu", Map.of());
        verify(actionsDOpportunite).surDecision(id, null, null, null, Map.of());
        org.mockito.Mockito.verifyNoInteractions(risques, opportunites);
    }
}
