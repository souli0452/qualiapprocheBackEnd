package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.client.ContexteClient;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.OrientationEnjeu;
import com.qualiapproche.planification.enumeration.TypeEnjeu;
import feign.FeignException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModuleEnjeuxTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final ContexteClient contexte = mock(ContexteClient.class);
    private final ModuleEnjeux module = new ModuleEnjeux(contexte);

    @Test
    @DisplayName("Priorité et nature de l'influence se traduisent dans le vocabulaire des risques ; archivé vaut obsolète")
    void traduction() {
        when(contexte.publies(DIRECTION)).thenReturn(new ContexteClient.EnjeuxPublies(List.of(
                enjeu("FAVORABLE", "HAUTE", true, false),
                enjeu("DEFAVORABLE", "MOYENNE", true, false),
                enjeu("MIXTE", null, false, true))));

        List<IFournisseurEnjeux.EnjeuExterne> lus = module.listerEnjeux(DIRECTION);

        assertThat(lus).extracting(IFournisseurEnjeux.EnjeuExterne::orientation)
                .containsExactly(OrientationEnjeu.OPPORTUNITE, OrientationEnjeu.MENACE, OrientationEnjeu.MIXTE);
        assertThat(lus).extracting(IFournisseurEnjeux.EnjeuExterne::importance)
                .containsExactly(ImportanceContexte.FORTE, ImportanceContexte.MOYENNE, ImportanceContexte.FAIBLE);
        assertThat(lus).extracting(IFournisseurEnjeux.EnjeuExterne::obsolete).containsExactly(false, false, true);
    }

    @Test
    @DisplayName("Un module injoignable échoue : une liste vide rendrait tous les liens obsolètes")
    void injoignable() {
        when(contexte.publies(DIRECTION)).thenThrow(mock(FeignException.class));

        assertThatThrownBy(() -> module.listerEnjeux(DIRECTION)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("ne répond pas");
    }

    private static ContexteClient.EnjeuPublie enjeu(String sens, String priorite, boolean pertinent, boolean archive) {
        return new ContexteClient.EnjeuPublie(UUID.randomUUID(), "ENJ-2026-001 — Enjeu", TypeEnjeu.EXTERNE, sens, priorite,
                pertinent, archive);
    }
}
