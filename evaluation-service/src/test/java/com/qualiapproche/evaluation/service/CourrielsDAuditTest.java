package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Le contenu des courriels d'audit : même texte que les anciens gabarits, valeurs absentes comprises. */
class CourrielsDAuditTest {

    @Test
    @DisplayName("Audit validé : période dans la phrase, titre du destinataire en motif")
    void auditValide() {
        EmailTemplatePayload c = CourrielsDAudit.annonce(AnnoncesDeLAudit.Geste.VALIDATION, "Awa Traoré",
                "Responsable d'équipe", "AUD-2026-012", "Achats", "01/02/2027", "03/02/2027", "PLA-01", "https://x/audit/1");

        assertThat(c.kicker()).isEqualTo("Audit validé");
        assertThat(c.paragraphs()).containsExactly(
                "L'audit AUD-2026-012 du processus Achats est validé, prévu du 01/02/2027 au 03/02/2027.");
        assertThat(c.metadata()).extracting(EmailMetaItem::label).containsExactly("Processus", "Période", "Votre rôle");
        assertThat(c.metadata()).contains(new EmailMetaItem("Votre rôle", "Responsable d'équipe"));
        assertThat(c.reason()).isEqualTo("Vous recevez ce message en tant que : Responsable d'équipe.");
    }

    @Test
    @DisplayName("Plan partagé sans dates ni lien : phrase courte, référence du plan, pas de bouton")
    void planPartage() {
        EmailTemplatePayload c = CourrielsDAudit.annonce(AnnoncesDeLAudit.Geste.PARTAGE_PLAN, "Awa Traoré",
                "Pilote du processus audité", "AUD-2026-012", "Achats", null, null, "PLA-01", null);

        assertThat(c.paragraphs()).containsExactly("Le plan de l'audit AUD-2026-012 du processus Achats vous est partagé.");
        assertThat(c.metadata()).contains(new EmailMetaItem("Plan d'audit", "PLA-01"));
        assertThat(c.cta()).isNull();
    }

    @Test
    @DisplayName("Relance de signature : ton d'avertissement, rapport en référence, qui relance")
    void relanceDeSignature() {
        EmailTemplatePayload c = CourrielsDAudit.relanceDeSignature("Issa Kaboré", "AUD-2026-012", "RAP-2026-004",
                "Approuvé par", "Awa Traoré", "https://x/audit/1");

        assertThat(c.tone()).isEqualTo(EmailTone.WARNING);
        assertThat(c.paragraphs()).containsExactly(
                "Le rapport de l'audit AUD-2026-012 (RAP-2026-004) attend votre visa — Approuvé par.",
                "Relance de Awa Traoré.");
        assertThat(c.highlight().value()).isEqualTo("RAP-2026-004");
        assertThat(c.cta().label()).isEqualTo("Ouvrir le rapport");
    }

    @Test
    @DisplayName("Rappel à un jour : singulier")
    void rappelSingulier() {
        EmailTemplatePayload c = CourrielsDAudit.rappel(null, null, "J-1", "AUD-1", "Achats", "02/02/2027", null, 1, "");

        assertThat(c.title()).isEqualTo("Un audit démarre dans 1 jour");
        assertThat(c.paragraphs().get(0)).endsWith("démarre dans 1 jour, le 02/02/2027.");
        assertThat(c.reason()).isNull();
        assertThat(c.cta()).isNull();
    }
}
