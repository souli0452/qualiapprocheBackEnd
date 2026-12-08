package com.qualiapproche.support.service;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Le courriel de partage d'un document, mis en page dans le gabarit maître. */
class MailServiceTest {

    private final Courriels courriels = mock(Courriels.class);
    private final UUID document = UUID.randomUUID();

    private EmailTemplatePayload partage(String lienDocument, String role) {
        new MailService(courriels, lienDocument).partageDeDocument("claire@exemple.fr", document, "Claire Martin",
                "PRO-GSI-004", "Gestion des sauvegardes", "PRO", "Service informatique", "Awa Traoré", role);
        ArgumentCaptor<EmailTemplatePayload> contenu = ArgumentCaptor.forClass(EmailTemplatePayload.class);
        verify(courriels).envoyerGabarit(eq("claire@exemple.fr"), isNull(), eq("Document partagé avec vous : PRO-GSI-004"),
                contenu.capture(), eq("document-qmsDocumentShare"));
        return contenu.getValue();
    }

    @Test
    @DisplayName("Lecture seule : fiche du document, droits, portée de l'accès et bouton vers le document")
    void lectureSeule() {
        EmailTemplatePayload c = partage("https://app.qualisira.test/gestion-documentaire/documents?documentId={id}",
                "READ_ONLY");

        assertThat(c.recipientName()).isEqualTo("Claire Martin");
        assertThat(c.highlight().value()).isEqualTo("PRO-GSI-004");
        assertThat(c.metadata()).containsExactly(new EmailMetaItem("Intitulé", "Gestion des sauvegardes"),
                new EmailMetaItem("Type", "PRO"), new EmailMetaItem("Service", "Service informatique"),
                new EmailMetaItem("Partagé par", "Awa Traoré"), new EmailMetaItem("Vos droits", "Lecture seule"));
        assertThat(c.recommendedAction()).isEqualTo("Vous pouvez consulter et télécharger ce document, sans le modifier.");
        assertThat(c.cta().url()).isEqualTo(
                "https://app.qualisira.test/gestion-documentaire/documents?documentId=" + document);
    }

    @Test
    @DisplayName("Écriture : droits élargis")
    void ecriture() {
        EmailTemplatePayload c = partage("https://app.qualisira.test/d/{id}", "WRITE");

        assertThat(c.metadata()).contains(new EmailMetaItem("Vos droits", "Lecture et écriture"));
        assertThat(c.recommendedAction()).startsWith("Vous pouvez consulter, modifier");
    }

    @Test
    @DisplayName("Sans FRONTEND_URL, le lien est relatif : pas de bouton plutôt qu'un lien mort")
    void sansFrontal() {
        assertThat(partage("/gestion-documentaire/documents?documentId={id}", "READ_ONLY").cta()).isNull();
    }
}
