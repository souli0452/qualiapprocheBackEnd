package com.qualiapproche.contexte.service;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.StatutPI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CourrielsDesPartiesInteresseesTest {

    private static final UUID RESPONSABLE = UUID.randomUUID();

    private final Courriels courriels = mock(Courriels.class);
    private final Organisme organisme = mock(Organisme.class);
    private final CourrielsDesPartiesInteressees service = new CourrielsDesPartiesInteressees(courriels, organisme);

    @Test
    @DisplayName("Le rejet s'écrit au responsable, avec son motif")
    void rejet() {
        joignable();
        PartieInteressee pi = fiche();
        pi.setMotifRejet("Hors périmètre");

        service.annoncerLeStatut(pi, StatutPI.REJETEE);

        EmailTemplatePayload contenu = contenu("PI rejetée — PI-2026-001", "piRejeteePourInfo");
        assertThat(contenu.recipientName()).isEqualTo("Awa Diallo");
        assertThat(contenu.metadata()).singleElement().satisfies(m -> assertThat(m.value()).isEqualTo("Hors périmètre"));
    }

    @Test
    @DisplayName("Une exigence dépassée s'annonce en retard")
    void exigenceEnRetard() {
        joignable();
        ExigencePI exigence = ExigencePI.builder().reference("EXI-2026-001").libelle("Délai")
                .partieInteresseeDenomination("Mairie").responsableExigenceId(RESPONSABLE)
                .dateEcheance(LocalDate.now().minusDays(2)).build();

        service.rappelerLEcheance(exigence);

        EmailTemplatePayload contenu = contenu("Exigence PI à traiter — EXI-2026-001", "piExigenceEcheance");
        assertThat(contenu.title()).contains("en retard");
        assertThat(contenu.metadata()).last().satisfies(m -> assertThat(m.value()).isEqualTo("2 jours"));
    }

    @Test
    @DisplayName("Ni brouillon annoncé, ni courriel sans adresse")
    void rienAEnvoyer() {
        service.annoncerLeStatut(fiche(), StatutPI.BROUILLON);
        service.rappelerLaRevue(fiche());

        verifyNoInteractions(courriels);
    }

    private void joignable() {
        when(organisme.courrielOuRien(RESPONSABLE.toString())).thenReturn("a@b.c");
        when(organisme.nomOuRien(RESPONSABLE.toString())).thenReturn("Awa Diallo");
    }

    private EmailTemplatePayload contenu(String objet, String modele) {
        ArgumentCaptor<EmailTemplatePayload> contenu = ArgumentCaptor.forClass(EmailTemplatePayload.class);
        verify(courriels).envoyerGabarit(eq("a@b.c"), isNull(), eq(objet), contenu.capture(), eq(modele));
        return contenu.getValue();
    }

    private static PartieInteressee fiche() {
        return PartieInteressee.builder().reference("PI-2026-001").denomination("Mairie").responsableId(RESPONSABLE).build();
    }
}
