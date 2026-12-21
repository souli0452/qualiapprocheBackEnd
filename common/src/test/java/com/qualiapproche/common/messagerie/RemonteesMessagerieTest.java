package com.qualiapproche.common.messagerie;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.TypeRemontee;
import jakarta.jms.TextMessage;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RemonteesMessagerieTest {
    private final LecteurDeMessages lecteur = new LecteurDeMessages(
            new ConvertisseurDesMessages(new ObjectMapper().findAndRegisterModules()));

    @Test
    void risquesEtOpportunites_vontALaPlanification_sansDeplacerLesAutresRappels() {
        assertThat(AdressesMessagerie.rappelsPour("RISQUE")).isEqualTo(AdressesMessagerie.RAPPELS_PLANIFICATION);
        assertThat(AdressesMessagerie.rappelsPour("OPPORTUNITE")).isEqualTo(AdressesMessagerie.RAPPELS_PLANIFICATION);
        assertThat(AdressesMessagerie.RAPPELS_PLANIFICATION)
                .isEqualTo("qualisira.circuit.rappels.planification-service");
        assertThat(AdressesMessagerie.rappelsPour("NON_CONFORMITE")).isEqualTo(AdressesMessagerie.RAPPELS_AMELIORATION);
        assertThat(AdressesMessagerie.rappelsPour("PLAN_ACTION")).isEqualTo(AdressesMessagerie.RAPPELS_AMELIORATION);
        assertThat(AdressesMessagerie.rappelsPour("DOCUMENT")).isEqualTo(AdressesMessagerie.RAPPELS_SUPPORT);
        assertThat(AdressesMessagerie.rappelsPour("RESULTAT_MESURE")).isEqualTo(AdressesMessagerie.RAPPELS_PLANIFICATION);
    }

    @Test
    void remonteeDeclaree_conserveToutLeContenuDeUC34() throws Exception {
        UUID declaration = UUID.randomUUID();
        UUID nc = UUID.randomUUID();
        UUID direction = UUID.randomUUID();
        UUID proche = UUID.randomUUID();
        String json = "{\"declarationId\":\"" + declaration + "\",\"nonConformiteId\":\"" + nc
                + "\",\"numeroNc\":\"NC-2026-001\",\"directionId\":\"" + direction
                + "\",\"type\":\"RISQUE\",\"intitule\":\"Rupture\","
                + "\"evenementRedouteOuBenefice\":\"Stock épuisé\",\"cause\":\"Fournisseur unique\","
                + "\"consequenceOuGain\":\"Arrêt de production\",\"niveauPressenti\":\"ELEVE\","
                + "\"risqueExistantProcheId\":\"" + proche + "\","
                + "\"risqueExistantProcheReference\":\"R-2026-003\",\"declareParId\":\"u-1\","
                + "\"declareParNom\":\"Awa\",\"declareeLe\":\"2026-12-18T12:00:00Z\"}";

        RemonteeDeclaree message = lecteur.lire(message(AdressesMessagerie.TYPE_REMONTEE_DECLAREE, json),
                RemonteeDeclaree.class).orElseThrow();

        assertThat(message.getDeclarationId()).isEqualTo(declaration);
        assertThat(message.getNonConformiteId()).isEqualTo(nc);
        assertThat(message.getDirectionId()).isEqualTo(direction);
        assertThat(message.getType()).isEqualTo(TypeRemontee.RISQUE);
        assertThat(message.getEvenementRedouteOuBenefice()).isEqualTo("Stock épuisé");
        assertThat(message.getCause()).isEqualTo("Fournisseur unique");
        assertThat(message.getConsequenceOuGain()).isEqualTo("Arrêt de production");
        assertThat(message.getNiveauPressenti()).isEqualTo(NiveauPressenti.ELEVE);
        assertThat(message.getRisqueExistantProcheId()).isEqualTo(proche);
        assertThat(message.getDeclareeLe()).hasToString("2026-12-18T12:00:00Z");
    }

    @Test
    void remonteeTraitee_porteDecisionReferenceEtMotif() throws Exception {
        UUID declaration = UUID.randomUUID();
        UUID nc = UUID.randomUUID();
        UUID element = UUID.randomUUID();
        String json = "{\"declarationId\":\"" + declaration + "\",\"nonConformiteId\":\"" + nc
                + "\",\"decision\":\"REQUALIFIEE\",\"elementId\":\"" + element
                + "\",\"reference\":\"O-2026-002\",\"typeRetenu\":\"OPPORTUNITE\","
                + "\"motif\":\"Bénéfice recherché\",\"traiteeLe\":\"2026-12-18T13:00:00Z\"}";

        RemonteeTraitee message = lecteur.lire(message(AdressesMessagerie.TYPE_REMONTEE_TRAITEE, json),
                RemonteeTraitee.class).orElseThrow();

        assertThat(message.getDeclarationId()).isEqualTo(declaration);
        assertThat(message.getNonConformiteId()).isEqualTo(nc);
        assertThat(message.getDecision()).isEqualTo(DecisionRemontee.REQUALIFIEE);
        assertThat(message.getElementId()).isEqualTo(element);
        assertThat(message.getReference()).isEqualTo("O-2026-002");
        assertThat(message.getTypeRetenu()).isEqualTo(TypeRemontee.OPPORTUNITE);
        assertThat(message.getMotif()).isEqualTo("Bénéfice recherché");
    }

    private static TextMessage message(String type, String json) throws Exception {
        TextMessage message = mock(TextMessage.class);
        when(message.getStringProperty(AdressesMessagerie.PROPRIETE_TYPE)).thenReturn(type);
        when(message.getStringProperty(AdressesMessagerie.PROPRIETE_IDENTIFIANT)).thenReturn(UUID.randomUUID().toString());
        when(message.getText()).thenReturn(json);
        return message;
    }
}
