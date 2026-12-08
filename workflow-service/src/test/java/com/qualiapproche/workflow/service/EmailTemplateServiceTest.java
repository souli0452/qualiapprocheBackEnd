package com.qualiapproche.workflow.service;

import com.qualiapproche.common.dto.ApercuDeCourrielDto;
import com.qualiapproche.common.dto.EmailTemplateDto;
import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.workflow.messagerie.MiseEnPageDesCourriels;
import com.qualiapproche.workflow.model.EmailTemplate;
import com.qualiapproche.workflow.repository.EmailTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les modèles de courriel vus de l'écran d'administration : rédaction, aperçu, rétablissement. */
class EmailTemplateServiceTest {

    private final EmailTemplateRepository depot = mock(EmailTemplateRepository.class);
    private final RenduDesCourriels rendu = mock(RenduDesCourriels.class);
    private final EmailTemplateService service = new EmailTemplateService(depot, new EmailTemplateMapper(),
            new ContenusLivres(), new MiseEnPageDesCourriels(), rendu);
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(depot.findByCode(any())).thenReturn(Optional.empty());
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static ContenuDeCourriel contenu(String titre) {
        return new ContenuDeCourriel(null, "GED", "Nouveau", titre, List.of("Bonjour[ {auteur}]."),
                null, null, null, "Ouvrir", null);
    }

    private EmailTemplate enBase(String code) {
        EmailTemplate t = EmailTemplate.builder().code(code).subject("Objet maison").body("<p>maison</p>").build();
        t.setId(id);
        when(depot.findById(id)).thenReturn(Optional.of(t));
        return t;
    }

    @Test
    @DisplayName("Création d'un modèle à contenu, sans HTML : il est enregistré tel quel")
    void creationAvecContenu() {
        EmailTemplateDto cree = service.createTemplate(EmailTemplateDto.builder().code("documentArchive")
                .subject("Document archivé – {reference}").contenu(contenu("Un document est archivé")).build());

        assertThat(cree.getContenu().titre()).isEqualTo("Un document est archivé");
        assertThat(cree.getBody()).isNull();
        assertThat(cree.isVersionLivreeDisponible()).isFalse();
    }

    @Test
    @DisplayName("Ni contenu ni corps, contenu sans titre, ou encadré secret : refusés, rien n'est écrit")
    void validation() {
        assertThatThrownBy(() -> service.createTemplate(EmailTemplateDto.builder().code("x").subject("s").build()))
                .hasMessageContaining("contenu");
        assertThatThrownBy(() -> service.createTemplate(EmailTemplateDto.builder().code("x").subject("s")
                .contenu(contenu(" ")).build())).hasMessageContaining("titre");
        ContenuDeCourriel secret = new ContenuDeCourriel(null, null, null, "t", null,
                new ContenuDeCourriel.Encadre(EmailHighlight.Type.SECRET, "Mot de passe", "x", null), null, null, null, null);
        assertThatThrownBy(() -> service.createTemplate(EmailTemplateDto.builder().code("x").subject("s")
                .contenu(secret).build())).hasMessageContaining("secret");
        assertThatThrownBy(() -> service.createTemplate(EmailTemplateDto.builder().code("x").body("<p/>").build()))
                .hasMessageContaining("objet");
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Rétablir un modèle livré : objet, contenu et corps d'origine reviennent")
    void retablir() {
        enBase("ncRecue");

        EmailTemplateDto retabli = service.retablir(id);

        assertThat(retabli.getSubject()).isEqualTo("Nouvelle non-conformité soumise à votre processus – {numeroNc}");
        assertThat(retabli.getContenu().titre()).isEqualTo("Une non-conformité a été soumise à votre processus");
        assertThat(retabli.getBody()).contains("max-width:600px");
        assertThat(retabli.isVersionLivreeDisponible()).isTrue();
    }

    @Test
    @DisplayName("Un modèle créé depuis l'écran n'a pas de version livrée à rétablir")
    void retablirSansVersionLivree() {
        enBase("documentArchive");

        assertThatThrownBy(() -> service.retablir(id)).hasMessageContaining("pas de version livrée");
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Aperçu d'un contenu : objet rempli, gabarit maître, logo intégré à l'image")
    void apercuDuContenu() {
        ApercuDeCourrielDto apercu = service.apercu(EmailTemplateDto.builder().subject("Dossier {numeroNc}")
                .contenu(contenu("Un document est archivé")).build());

        assertThat(apercu.sujet()).isEqualTo("Dossier NFQT-GSI-2026-00003");
        assertThat(apercu.html()).contains("Un document est archivé", "Bonjour Issa Kaboré.",
                "data:image/png;base64,").doesNotContain("cid:");
        assertThat(apercu.texte()).contains("Un document est archivé");
    }

    @Test
    @DisplayName("Aperçu d'un corps HTML (mode avancé) : rendu comme à l'envoi")
    void apercuDuCorps() {
        when(rendu.corps(any(), any())).thenReturn("<p>rendu</p>");

        assertThat(service.apercu(EmailTemplateDto.builder().subject("s").body("<p>{fullName}</p>").build()).html())
                .isEqualTo("<p>rendu</p>");
        assertThatThrownBy(() -> service.apercu(EmailTemplateDto.builder().subject("s").build()))
                .hasMessageContaining("Rien à prévisualiser");
    }
}
