package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.EcartDAudit;
import com.qualiapproche.evaluation.entities.Constat;
import com.qualiapproche.evaluation.entities.NotationCritere;
import com.qualiapproche.evaluation.messagerie.MessageSortant;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.NotationCritereRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les écarts transmis sans numéro le redemandent, marqués « rattrapage » : jamais de nouveau dossier. */
class RattrapageDesNumerosNCTest {

    @Test
    @DisplayName("Chaque écart transmis sans numéro redemande le sien, par sa clé d'origine")
    @SuppressWarnings("unchecked")
    void chaque_ecart_sans_numero_redemande_le_sien() {
        ConstatRepository constats = Mockito.mock(ConstatRepository.class);
        NotationCritereRepository notations = Mockito.mock(NotationCritereRepository.class);
        BoiteDEnvoi<MessageSortant> boite = Mockito.mock(BoiteDEnvoi.class);
        Constat c = Constat.builder().build();
        c.setId(UUID.randomUUID());
        NotationCritere n = NotationCritere.builder().build();
        n.setId(UUID.randomUUID());
        when(constats.findTop500ByNonConformiteIdIsNotNullAndNumeroNonConformiteIsNull()).thenReturn(List.of(c));
        when(notations.findTop500ByNonConformiteIdIsNotNullAndNumeroNonConformiteIsNull()).thenReturn(List.of(n));

        int demandes = new RattrapageDesNumerosNC(constats, notations, boite).rattraper();

        assertThat(demandes).isEqualTo(2);
        ArgumentCaptor<Object> contenu = ArgumentCaptor.forClass(Object.class);
        verify(boite, times(2)).deposer(eq(AdressesMessagerie.ECARTS_D_AUDIT), eq(AdressesMessagerie.TYPE_ECART_D_AUDIT),
                contenu.capture());
        assertThat(contenu.getAllValues()).map(EcartDAudit.class::cast)
                .allSatisfy(m -> assertThat(m.isRattrapage()).isTrue())
                .extracting(m -> m.getEcart().getCleOrigine())
                .containsExactly("AUDIT-CONSTAT:" + c.getId(), "AUDIT-RQAPBF:" + n.getId());
    }
}
