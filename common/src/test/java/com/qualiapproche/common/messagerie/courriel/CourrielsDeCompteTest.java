package com.qualiapproche.common.messagerie.courriel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Le contenu des courriels de compte : le secret dans l'encadré, jamais dans l'aperçu. */
class CourrielsDeCompteTest {

    @Test
    @DisplayName("Activation : secret en encadré, bouton et lien de secours, ton neutre")
    void activation() {
        EmailTemplatePayload c = CourrielsDeCompte.activation("Claire", "Martin", "quXQ!OL6",
                "https://app.qualisira.test/verify-email?token=abc");

        assertThat(c.tone()).isEqualTo(EmailTone.NEUTRAL);
        assertThat(c.porteUnSecret()).isTrue();
        assertThat(c.recipientName()).isEqualTo("Claire Martin");
        assertThat(c.cta().label()).isEqualTo("Activer mon compte");
        assertThat(c.fallbackUrl()).isEqualTo(c.cta().url());
        assertThat(c.preheader()).doesNotContain("quXQ!OL6", "token");
    }

    @Test
    @DisplayName("Réinitialisation : pas de secret affiché, mais l'avertissement en cas de demande non sollicitée")
    void reinitialisation() {
        EmailTemplatePayload c = CourrielsDeCompte.reinitialisation("https://app.qualisira.test/reset?token=xyz");

        assertThat(c.porteUnSecret()).isFalse();
        assertThat(c.highlight().label()).isEqualTo("Vous n'êtes pas à l'origine de cette demande ?");
        assertThat(c.preheader()).doesNotContain("token");
        assertThat(c.recipientName()).isNull();
    }

    @Test
    @DisplayName("Valeurs absentes : ni salutation, ni encadré vide, ni bouton sans lien")
    void valeursAbsentes() {
        EmailTemplatePayload c = CourrielsDeCompte.activation(" ", null, null, "");

        assertThat(c.recipientName()).isNull();
        assertThat(c.highlight()).isNull();
        assertThat(c.cta()).isNull();
        assertThat(c.fallbackUrl()).isNull();
        assertThat(CourrielsDeCompte.nouveauMotDePasse("Provisoire9!", null).cta()).isNull();
    }
}
