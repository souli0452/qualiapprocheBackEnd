package com.qualiapproche.planification.messagerie;

import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.planification.pilotage.resultat.ResultatService;
import com.qualiapproche.planification.risque.RisqueService;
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
    private final RappelsDuCircuit rappels =
            new RappelsDuCircuit(resultats, risques, dedoublonnage, mock(LecteurDeMessages.class));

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
    }

    @Test
    @DisplayName("Un rappel sur un risque transmet l'état atteint et la transition jouée au registre")
    void rappel_de_risque() {
        UUID id = UUID.randomUUID();
        when(dedoublonnage.premiereLivraison("m4")).thenReturn(true);
        RappelDuCircuit rappel = rappel("RISQUE", id, "EN_COURS", null);
        rappel.setContenu(Map.of("status", "EN_COURS", "etatCode", "A_VALIDER", "decision", "PROPOSER_A_LA_VALIDATION"));

        rappels.recevoir(rappel, "m4");

        verify(risques).surDecisionDuCircuit(id, "EN_COURS", "A_VALIDER", "PROPOSER_A_LA_VALIDATION", null);
        verify(resultats, never()).surDecisionDuCircuit(any(), anyString(), any(), any(), any());
    }
}
