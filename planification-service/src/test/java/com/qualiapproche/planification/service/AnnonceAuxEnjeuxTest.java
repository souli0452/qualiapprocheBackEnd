package com.qualiapproche.planification.service;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.RisqueLieModifie;
import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnnonceAuxEnjeuxTest {

    private final LienContexteRepository liens = mock(LienContexteRepository.class);
    private final EnjeuRefRepository enjeux = mock(EnjeuRefRepository.class);
    @SuppressWarnings("unchecked")
    private final BoiteDEnvoi<MessageSortant> boite = mock(BoiteDEnvoi.class);
    private final AnnonceAuxEnjeux annonces = new AnnonceAuxEnjeux(liens, enjeux, boite);

    @Test
    @DisplayName("Un risque sans enjeu n'annonce rien ; lié, il nomme l'enjeu par l'identifiant de son module")
    void annonce() {
        Risque risque = new Risque();
        risque.setId(UUID.randomUUID());
        risque.setDirectionId(UUID.randomUUID());
        annonces.risque(risque, RisqueLieModifie.Evenement.CLOS);
        verify(boite, never()).deposer(any(), any(), any());

        UUID externe = UUID.randomUUID();
        EnjeuRef enjeu = new EnjeuRef();
        enjeu.setId(UUID.randomUUID());
        enjeu.setIdExterne(externe.toString());
        EnjeuRef saisi = new EnjeuRef();
        saisi.setIdExterne("ENJ-MANUEL-3");
        LienContexte lien = new LienContexte();
        lien.setEnjeuId(enjeu.getId());
        when(liens.findAllByDirectionIdAndElementTypeAndElementIdAndObsoleteFalse(any(), any(), any())).thenReturn(List.of(lien));
        when(enjeux.findAllById(any())).thenReturn(List.of(enjeu, saisi));

        annonces.risque(risque, RisqueLieModifie.Evenement.CLOS);

        ArgumentCaptor<RisqueLieModifie> message = ArgumentCaptor.forClass(RisqueLieModifie.class);
        verify(boite).deposer(eq(AdressesMessagerie.RISQUES_LIES), eq(AdressesMessagerie.TYPE_RISQUE_LIE_MODIFIE), message.capture());
        assertThat(message.getValue().getEnjeuIds()).containsExactly(externe);
    }
}
