package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.amelioration.entities.PlanAction;
import com.qualiapproche.amelioration.utils.ReglagesOrganisation;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;

import static com.qualiapproche.common.utils.ClesReglages.RESPONSABLE_QUALITE_EMAIL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les relances d'échéance d'un plan d'action : à venir, dernier jour, dépassée. */
class RappelsDEcheanceParCourrielTest {

    private static final String LIEN = "https://app.qualisira.test/traitement-action/non-traiter";

    private final Courriels courriels = mock(Courriels.class);
    private final ReglagesOrganisation reglages = mock(ReglagesOrganisation.class);
    private final RappelsDEcheanceParCourriel rappels = new RappelsDEcheanceParCourriel(courriels, reglages);

    private static PlanAction plan() {
        PlanAction plan = new PlanAction();
        plan.setNumeroOdre("3");
        plan.setNumeroNc("NFQT-GSI-2026-00003");
        plan.setResponsableNomComplet("Joe Dav");
        plan.setResponsableEmail("joe@exemple.bf");
        plan.setDateEcheance(LocalDate.of(2026, 12, 10));
        return plan;
    }

    @Test
    @DisplayName("À venir : ton d'avertissement, délai restant, action attendue, responsable qualité en copie")
    void aVenir() {
        when(reglages.valeur(RESPONSABLE_QUALITE_EMAIL)).thenReturn("rq@exemple.bf");

        rappels.envoyer(plan(), 2, "Traitement du plan d'action N° ordre 3", LIEN);

        ArgumentCaptor<EmailTemplatePayload> aContenu = ArgumentCaptor.forClass(EmailTemplatePayload.class);
        verify(courriels).envoyerGabarit(eq("joe@exemple.bf"), eq("rq@exemple.bf"),
                eq("Traitement du plan d'action N° ordre 3"), aContenu.capture(), eq("alertePlanAction"));
        EmailTemplatePayload c = aContenu.getValue();
        assertThat(c.tone()).isEqualTo(EmailTone.WARNING);
        assertThat(c.kicker()).isEqualTo("Échéance à venir");
        assertThat(c.recipientName()).isEqualTo("Joe Dav");
        assertThat(c.highlight()).isEqualTo(EmailHighlight.reference("Référence", "NFQT-GSI-2026-00003", null));
        assertThat(c.metadata()).containsExactly(new EmailMetaItem("Plan d'action", "N° 3"),
                new EmailMetaItem("Échéance", "10/12/2026"), new EmailMetaItem("Délai restant", "2 jours"));
        assertThat(c.recommendedAction()).isNotBlank();
        assertThat(c.cta().label()).isEqualTo("Ouvrir le plan d'action");
        assertThat(c.cta().url()).isEqualTo(LIEN);
    }

    @Test
    @DisplayName("Dernier jour : avertissement, sans délai restant ; sans responsable qualité, pas de copie")
    void dernierJour() {
        rappels.envoyer(plan(), 0, "s", LIEN);

        ArgumentCaptor<EmailTemplatePayload> aContenu = ArgumentCaptor.forClass(EmailTemplatePayload.class);
        verify(courriels).envoyerGabarit(eq("joe@exemple.bf"), isNull(), eq("s"), aContenu.capture(), eq("alerteLastDay"));
        EmailTemplatePayload c = aContenu.getValue();
        assertThat(c.tone()).isEqualTo(EmailTone.WARNING);
        assertThat(c.title()).isEqualTo("Votre plan d'action arrive à échéance aujourd'hui");
        assertThat(c.paragraphs().get(0)).contains("la non-conformité NFQT-GSI-2026-00003");
        assertThat(c.metadata()).extracting(EmailMetaItem::label).doesNotContain("Délai restant", "Retard");
        assertThat(c.cta().label()).isEqualTo("Soumettre mes réalisations");
    }

    @Test
    @DisplayName("Dépassée : ton critique, retard chiffré au singulier comme au pluriel")
    void depassee() {
        EmailTemplatePayload unJour = RappelsDEcheanceParCourriel.contenu(plan(), -1, LIEN);
        EmailTemplatePayload troisJours = RappelsDEcheanceParCourriel.contenu(plan(), -3, LIEN);

        assertThat(unJour.tone()).isEqualTo(EmailTone.DANGER);
        assertThat(unJour.highlight().type()).isEqualTo(EmailHighlight.Type.CALLOUT);
        assertThat(unJour.highlight().hint()).isEqualTo("Échéance dépassée de 1 jour.");
        assertThat(troisJours.metadata()).contains(new EmailMetaItem("Retard", "3 jours"));
        assertThat(troisJours.cta().label()).isEqualTo("Régulariser le dossier");
        assertThat(RappelsDEcheanceParCourriel.origine(-3)).isEqualTo("alerteEpuise");
    }

    @Test
    @DisplayName("Plan incomplet : ni encadré, ni bouton, des phrases encore correctes")
    void planIncomplet() {
        PlanAction plan = new PlanAction();

        EmailTemplatePayload c = RappelsDEcheanceParCourriel.contenu(plan, -2, " ");

        assertThat(c.highlight()).isNull();
        assertThat(c.cta()).isNull();
        assertThat(c.recipientName()).isNull();
        assertThat(c.paragraphs().get(0)).startsWith("Le délai imparti au traitement du plan d'action associé à la non-conformité est dépassé.");
        assertThat(c.metadata()).containsExactly(new EmailMetaItem("Retard", "2 jours"));
    }
}
