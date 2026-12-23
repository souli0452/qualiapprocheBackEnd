package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.JournalPilotage;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Le journal (UC-25) : une ligne par champ réellement changé, avec l'avant et l'après. */
class JournalTest {

    private final JournalPilotageRepository depot = mock(JournalPilotageRepository.class);
    private final Journal journal = new Journal(depot);
    private final Journal.Objet indicateur = new Journal.Objet("Indicateur", UUID.randomUUID(), "IND-GSI-01", UUID.randomUUID(),
            UUID.randomUUID());

    private static Map<String, Object> releve(Object cible, Object seuil, Object poids) {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("cible", cible);
        releve.put("seuilCritique", seuil);
        releve.put("poids", poids);
        return releve;
    }

    @Test
    @DisplayName("Seuls les champs changés sont journalisés, avec l'ancienne et la nouvelle valeur")
    @SuppressWarnings("unchecked")
    void seuls_les_champs_changes() {
        journal.modifications(indicateur, releve("98", "95", 2), releve("99", "95", 3));

        ArgumentCaptor<List<JournalPilotage>> lignes = ArgumentCaptor.forClass(List.class);
        verify(depot).saveAll(lignes.capture());
        assertThat(lignes.getValue()).extracting(JournalPilotage::getChamp).containsExactly("cible", "poids");
        assertThat(lignes.getValue().get(0).getAncienneValeur()).isEqualTo("98");
        assertThat(lignes.getValue().get(0).getNouvelleValeur()).isEqualTo("99");
        assertThat(lignes.getValue()).allSatisfy(l -> {
            assertThat(l.getAction()).isEqualTo(ActionJournal.MODIFICATION);
            assertThat(l.getEntiteCode()).isEqualTo("IND-GSI-01");
        });
    }

    @Test
    @DisplayName("Rien n'est écrit quand rien n'a changé")
    void rien_si_rien_ne_change() {
        journal.modifications(indicateur, releve("98", null, 2), releve("98", null, 2));

        verify(depot, never()).saveAll(any());
    }
}
