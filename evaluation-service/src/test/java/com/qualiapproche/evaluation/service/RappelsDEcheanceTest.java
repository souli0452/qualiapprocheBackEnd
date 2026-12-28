package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.evaluation.client.AnnuaireClient;
import com.qualiapproche.evaluation.client.StructuresClient;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.RappelEcheance;
import com.qualiapproche.evaluation.entities.RegleNotification;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.PlanAuditRepository;
import com.qualiapproche.evaluation.repository.RappelEcheanceRepository;
import com.qualiapproche.evaluation.repository.RegleNotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.transaction.PlatformTransactionManager;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les rappels d'échéance partent par courriel, aux personnes que la règle désigne. */
class RappelsDEcheanceTest {

    private final AnnuaireClient annuaire = Mockito.mock(AnnuaireClient.class);
    private final StructuresClient structures = Mockito.mock(StructuresClient.class);
    private final Courriels courriels = Mockito.mock(Courriels.class);
    private AnnoncesDeLAudit annonces;

    private final UUID processus = UUID.randomUUID();
    private final UUID direction = UUID.randomUUID();
    private Audit audit;

    @BeforeEach
    void preparer() {
        annonces = new AnnoncesDeLAudit(Mockito.mock(AuditRepository.class), Mockito.mock(PlanAuditRepository.class),
                annuaire, structures, courriels, "https://qualisira.test/gestion-audit/programme/{id}",
                Mockito.mock(PlatformTransactionManager.class));

        Auditeur chef = Auditeur.builder().utilisateurId("chef").build();
        Auditeur membre = Auditeur.builder().utilisateurId("membre").build();
        audit = Audit.builder().reference("AUD-2026-030").statut(StatutAudit.EN_PREPARATION).processusId(processus)
                .dateDebutPrevue(LocalDate.now().plusDays(10)).dateFinPrevue(LocalDate.now().plusDays(12))
                .responsableEquipe(chef).build();
        audit.setId(UUID.randomUUID());
        audit.setDirectionId(direction);
        audit.getMembresEquipe().add(membre);

        when(annuaire.utilisateur("chef")).thenReturn(Map.of("nomComplet", "Awa Traoré", "email", "awa@exemple.bf"));
        when(annuaire.utilisateur("membre")).thenReturn(Map.of("nomComplet", "Issa Kaboré", "email", "issa@exemple.bf"));
        when(annuaire.porteursDuRole(AnnoncesDeLAudit.ROLE_PILOTE, processus.toString())).thenReturn(Map.of("data",
                List.of(Map.of("nomComplet", "Pilote Achats", "email", "pilote@exemple.bf"))));
        when(annuaire.porteursDuRole("RESPONSABLE_QUALITE", direction.toString())).thenReturn(Map.of("data",
                List.of(Map.of("nomComplet", "Awa Traoré", "email", "AWA@exemple.bf"))));
    }

    @Test
    @DisplayName("Audit validé : le responsable, les auditeurs et le pilote sont prévenus, chacun à son titre")
    void l_audit_valide_previent_chacun_a_son_titre() {
        // Le responsable cité aussi parmi les membres n'est prévenu qu'une fois, comme responsable.
        audit.getMembresEquipe().add(audit.getResponsableEquipe());

        assertThat(annonces.destinataires(audit, AnnoncesDeLAudit.Geste.VALIDATION))
                .extracting(AnnoncesDeLAudit.Destinataire::email, AnnoncesDeLAudit.Destinataire::titre)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("awa@exemple.bf", "Responsable d'équipe"),
                        org.assertj.core.groups.Tuple.tuple("issa@exemple.bf", "Auditeur associé"),
                        org.assertj.core.groups.Tuple.tuple("pilote@exemple.bf", "Pilote du processus audité"));
    }

    @Test
    @DisplayName("Chaque rôle de la règle devient ses porteurs pour cet audit ; une adresse reste telle quelle")
    void chaque_role_devient_ses_porteurs() {
        List<AnnoncesDeLAudit.Destinataire> destinataires = annonces.destinatairesDuRappel(audit,
                "Équipe d'audit, Pilote du processus audité,Responsable qualité, direction@exemple.bf, Inconnu");

        // La responsable qualité est aussi cheffe d'équipe : une seule ligne pour elle.
        assertThat(destinataires).extracting(AnnoncesDeLAudit.Destinataire::email)
                .containsExactly("awa@exemple.bf", "issa@exemple.bf", "pilote@exemple.bf", "direction@exemple.bf");
    }

    @Test
    @DisplayName("Le responsable d'équipe seul ne prévient pas les membres")
    void le_responsable_d_equipe_seul() {
        assertThat(annonces.destinatairesDuRappel(audit, "Responsable d'équipe"))
                .extracting(AnnoncesDeLAudit.Destinataire::email).containsExactly("awa@exemple.bf");
    }

    @Test
    @DisplayName("Un courriel par destinataire, rendu par le gabarit, avec le lien de l'audit")
    void un_courriel_par_destinataire() {
        int deposes = annonces.rappeler(audit, "Rappel avant démarrage d'audit", 10, "Équipe d'audit");

        assertThat(deposes).isEqualTo(2);
        ArgumentCaptor<com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload> contenu =
                ArgumentCaptor.forClass(com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload.class);
        verify(courriels).envoyerGabarit(eq("awa@exemple.bf"), isNull(),
                eq("Rappel — l'audit AUD-2026-030 démarre dans 10 jours"), contenu.capture(), eq("rappel-echeance-audit"));
        assertThat(contenu.getValue().recipientName()).isEqualTo("Awa Traoré");
        assertThat(contenu.getValue().title()).isEqualTo("Un audit démarre dans 10 jours");
        assertThat(contenu.getValue().paragraphs().get(0)).contains("AUD-2026-030", "10 jours");
        assertThat(contenu.getValue().reason()).isEqualTo("Vous recevez ce message en tant que : Équipe d'audit.");
        assertThat(contenu.getValue().cta().url()).isEqualTo("https://qualisira.test/gestion-audit/programme/" + audit.getId());
        verify(courriels).envoyerGabarit(eq("issa@exemple.bf"), isNull(), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("La ronde envoie le rappel du jour une fois, et pas le lendemain de la même règle")
    void la_ronde_envoie_le_rappel_une_fois() {
        AuditRepository audits = Mockito.mock(AuditRepository.class);
        RegleNotificationRepository regles = Mockito.mock(RegleNotificationRepository.class);
        RappelEcheanceRepository rappels = Mockito.mock(RappelEcheanceRepository.class);
        RegleNotification regle = RegleNotification.builder().libelle("J-10").delaiJours(10).actif(true)
                .destinataires("Équipe d'audit").build();
        regle.setId(UUID.randomUUID());
        regle.setDirectionId(direction);
        when(audits.findAllByStatutIn(any())).thenReturn(List.of(audit));
        when(regles.findAll()).thenReturn(List.of(regle));
        SurveillanceDesEcheances ronde = new SurveillanceDesEcheances(audits, regles, rappels, annonces);

        ronde.ronde();
        when(rappels.existsByAuditIdAndRegleIdAndDateRappel(any(), any(), any())).thenReturn(true);
        ronde.ronde();

        verify(rappels, times(1)).save(any(RappelEcheance.class));
        verify(courriels, times(2)).envoyerGabarit(anyString(), isNull(), anyString(), any(), eq("rappel-echeance-audit"));
    }

    @Test
    @DisplayName("Une règle sans destinataire trace le rappel sans rien envoyer")
    void sans_destinataire_rien_ne_part() {
        assertThat(annonces.rappeler(audit, "J-10", 10, null)).isZero();
        verify(courriels, never()).envoyerGabarit(any(), any(), any(), any(), any());
    }
}
