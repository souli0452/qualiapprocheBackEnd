package com.qualiapproche.contexte.service;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.messagerie.MessageSortant;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BrouillonsOubliesTest {

    @Test
    @DisplayName("Le brouillon de trente jours sonne chez son créateur, sous une clé qui ne sonne qu'une fois (E0)")
    void rappel() {
        EnjeuRepository depot = mock(EnjeuRepository.class);
        BoiteDEnvoi<MessageSortant> boite = mock();
        Enjeu brouillon = Fiches.complete(StatutEnjeu.BROUILLON);
        brouillon.setCreatedById("createur");
        when(depot.findAllByStatutAndArchiveFalseAndCreatedAtBetween(any(), any(), any())).thenReturn(List.of(brouillon));

        new BrouillonsOublies(depot, boite, "http://ecran/enjeux?enjeuId={id}").rappeler(LocalDate.of(2027, 3, 31));

        verify(depot).findAllByStatutAndArchiveFalseAndCreatedAtBetween(StatutEnjeu.BROUILLON,
                LocalDate.of(2027, 2, 22).atStartOfDay(), LocalDate.of(2027, 3, 1).atTime(LocalTime.MAX));
        ArgumentCaptor<DepotNotificationDto> depose = ArgumentCaptor.forClass(DepotNotificationDto.class);
        verify(boite).deposer(eq(AdressesMessagerie.DEPOTS_DE_NOTIFICATION), any(), depose.capture());
        assertThat(depose.getValue().destinataireId()).isEqualTo("createur");
        assertThat(depose.getValue().cleUnicite()).isEqualTo("ENJEU_BROUILLON:" + brouillon.getId());
        assertThat(depose.getValue().lien()).endsWith(brouillon.getId().toString());
    }
}
