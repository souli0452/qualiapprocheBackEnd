package com.qualiapproche.workflow.service;

import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.workflow.model.DescriptionDeDossier;
import com.qualiapproche.workflow.model.WorkflowFieldValue;
import com.qualiapproche.workflow.repository.DescriptionDeDossierRepository;
import com.qualiapproche.workflow.repository.WorkflowFieldValueRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DescriptionsDesDossiersTest {

    private final DescriptionDeDossierRepository depot = mock(DescriptionDeDossierRepository.class);
    private final WorkflowFieldValueRepository saisies = mock(WorkflowFieldValueRepository.class);
    private final DescriptionsDesDossiers descriptions = new DescriptionsDesDossiers(depot, saisies);
    private final UUID risque = UUID.randomUUID();
    private final Instant midi = Instant.parse("2026-12-23T12:00:00Z");

    private void enPlace(Map<String, String> valeurs) {
        when(depot.findById(risque.toString()))
                .thenReturn(Optional.of(new DescriptionDeDossier(risque.toString(), valeurs, midi)));
    }

    @Test
    @DisplayName("Une description attardée n'efface pas la plus récente")
    void attardee() {
        enPlace(Map.of("intitule", "Récent"));

        descriptions.enregistrer(new DescriptionDuDossier(risque, Map.of("intitule", "Ancien"), midi.minusSeconds(5)));
        verify(depot, never()).save(any());

        descriptions.enregistrer(new DescriptionDuDossier(risque, Map.of("intitule", "Neuf"), midi.plusSeconds(5)));
        verify(depot).save(any());
    }

    @Test
    @DisplayName("La prochaine revue se déduit du délai annoncé par le module")
    void prochaineRevue() {
        enPlace(Map.of("moisAvantRevue", "6"));

        assertThat(descriptions.valeurs(risque.toString(), null)).containsEntry("dateProchaineRevue",
                LocalDate.now().plusMonths(6).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
    }

    @Test
    @DisplayName("Les saisies des décisions sont lisibles, et une ressource inconnue ne donne rien")
    void saisiesDesDecisions() {
        WorkflowFieldValue date = new WorkflowFieldValue();
        date.setFieldName("dateReexamen");
        date.setValue("2027-03-15");
        when(saisies.saisiesDesInstances(any())).thenReturn(List.of(date));

        assertThat(descriptions.valeurs(null, UUID.randomUUID().toString())).containsEntry("dateReexamen", "15/03/2027");
        assertThat(descriptions.valeurs(risque.toString(), "")).isEmpty();
    }
}
