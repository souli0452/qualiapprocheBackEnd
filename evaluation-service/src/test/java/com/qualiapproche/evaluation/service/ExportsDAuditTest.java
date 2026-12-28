package com.qualiapproche.evaluation.service;

import com.qualiapproche.evaluation.client.Annuaire;
import com.qualiapproche.evaluation.dto.AuditDto;
import com.qualiapproche.evaluation.entities.ActivitePlan;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Constat;
import com.qualiapproche.evaluation.entities.PlanAudit;
import com.qualiapproche.evaluation.entities.TypeConstat;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutConstat;
import com.qualiapproche.evaluation.enumeration.StatutPlanAudit;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.EvaluationRQAPBFRepository;
import com.qualiapproche.evaluation.repository.PlanAuditRepository;
import com.qualiapproche.evaluation.repository.PreuveConstatRepository;
import com.qualiapproche.evaluation.repository.SignatureRepository;
import com.qualiapproche.evaluation.repository.TypeConstatRepository;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.RenduDocument;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Les exports du plan et du rapport, rendus pour de vrai et relus : les quatre défauts de la note
 * « retour dev backend — exports audit » (recette, obs. 17 et 24).
 */
class ExportsDAuditTest {

    private final AuditService audits = Mockito.mock(AuditService.class);
    private final ConstatRepository constats = Mockito.mock(ConstatRepository.class);
    private final PlanAuditRepository plans = Mockito.mock(PlanAuditRepository.class);
    private final IdentiteDeLOrganisme organisme = Mockito.mock(IdentiteDeLOrganisme.class);
    private DocumentsAuditService documents;
    private Audit audit;

    @BeforeEach
    void preparer() {
        Annuaire annuaire = Mockito.mock(Annuaire.class);
        when(annuaire.structure(any())).thenReturn("Achats");
        when(annuaire.personne(any())).thenReturn("Awa Traoré");
        documents = new DocumentsAuditService(audits, constats, Mockito.mock(TypeConstatRepository.class), plans,
                Mockito.mock(SignatureRepository.class), Mockito.mock(EvaluationRQAPBFRepository.class), annuaire,
                new RenduDocument(), Mockito.mock(PreuveConstatRepository.class),
                Mockito.mock(GrilleDesMentionsRQAPBF.class), organisme);

        audit = Audit.builder().reference("AUD-2026-040").statut(StatutAudit.EN_COURS).processusId(UUID.randomUUID())
                .dateDebutPrevue(LocalDate.of(2026, 11, 2)).dateFinPrevue(LocalDate.of(2026, 11, 3)).build();
        audit.setId(UUID.randomUUID());
        when(audits.sienOuRien(audit.getId())).thenReturn(audit);
        when(audits.exigerRapportLisible(audit.getId())).thenReturn(audit);
        when(audits.lire(audit.getId())).thenReturn(AuditDto.builder().id(audit.getId()).reference("AUD-2026-040")
                .referentiels(List.of("ISO 9001")).build());

        TypeConstat nature = TypeConstat.builder().libelle("Non-conformité mineure").genereNonConformite(true).build();
        nature.setId(UUID.randomUUID());
        Constat ancien = Constat.builder().audit(audit).statut(StatutConstat.PUBLIE).nature(nature)
                .critereAudit("8.5.1").observation("Registres incomplets.").build();
        ancien.setId(UUID.randomUUID());
        ancien.setNonConformiteId(UUID.randomUUID());
        when(constats.findAllByAuditIdAndStatutOrderByDateSaisieAsc(audit.getId(), StatutConstat.PUBLIE))
                .thenReturn(List.of(ancien));

        PlanAudit plan = PlanAudit.builder().audit(audit).reference("PLA-2026-007").statut(StatutPlanAudit.PARTAGE)
                .version(2).reviseLe(LocalDateTime.of(2026, 10, 30, 9, 0)).revisePar("Awa Traoré")
                .datePartage(LocalDateTime.of(2026, 10, 31, 14, 0)).build();
        plan.getActivites().add(ActivitePlan.builder().plan(plan).libelleActivite("Réunion d'ouverture")
                .auditeur("Awa Traoré").personnesAuditees("Pilote achats, Acheteur senior").build());
        plan.getActivites().add(ActivitePlan.builder().plan(plan).libelleActivite("Revue des commandes")
                .auditeur("Awa Traoré").personnesAuditees("acheteur senior; Magasinier").build());
        when(plans.findByAuditId(audit.getId())).thenReturn(Optional.of(plan));

        when(organisme.enTete()).thenReturn(new ModeleDeDocument.EnTete("Agence Burkinabè de Normalisation",
                "01 BP 1234 Ouagadougou", "qualite@abnorm.bf", "+226 25 00 00 00", null));
    }

    private static String texte(byte[] docx) throws Exception {
        try (XWPFDocument relu = new XWPFDocument(new ByteArrayInputStream(docx));
             XWPFWordExtractor extraction = new XWPFWordExtractor(relu)) {
            return extraction.getText();
        }
    }

    @Test
    @DisplayName("Rapport : plus de « ouverte », personnes auditées du plan, organisme et cartouche")
    void le_rapport_corrige_les_quatre_defauts() throws Exception {
        String texte = texte(documents.rapportEnDocument(audit.getId(), RenduDocument.Format.WORD).contenu());

        assertThat(texte).doesNotContain("\touverte", "Non-conformité ouverte")
                .contains("Numéro en cours de rattachement");
        // Chaque personne une fois, dans l'ordre des créneaux, quelle que soit la casse ou le séparateur.
        assertThat(texte).contains("Personnes auditées : Pilote achats, Acheteur senior, Magasinier");
        assertThat(texte).contains("Agence Burkinabè de Normalisation", "Tél. +226 25 00 00 00",
                "Approbation du rapport — circuit en cours", "Non encore envoyé en signature");
    }

    @Test
    @DisplayName("Rapport : page de garde seule, et recommandations avant les conclusions")
    void le_rapport_s_ouvre_sur_sa_page_de_garde() throws Exception {
        String word = texte(documents.rapportEnDocument(audit.getId(), RenduDocument.Format.WORD).contenu());
        assertThat(word.indexOf(". Recommandations")).isPositive().isLessThan(word.indexOf(". Conclusions"));

        byte[] pdf = documents.rapportEnDocument(audit.getId(), RenduDocument.Format.PDF).contenu();
        try (org.apache.pdfbox.pdmodel.PDDocument lu = org.apache.pdfbox.pdmodel.PDDocument.load(pdf)) {
            org.apache.pdfbox.text.PDFTextStripper lecteur = new org.apache.pdfbox.text.PDFTextStripper();
            lecteur.setEndPage(1);
            assertThat(lecteur.getText(lu)).contains("AUD-2026-040").doesNotContain("1. Contexte");
            lecteur.setStartPage(2);
            lecteur.setEndPage(2);
            assertThat(lecteur.getText(lu)).contains("1. Contexte");
        }
    }

    @Test
    @DisplayName("Rapport : une rubrique ajoutée s'imprime à sa place, avant les recommandations")
    void le_rapport_porte_les_rubriques_ajoutees() throws Exception {
        audits.lire(audit.getId()).setRubriquesRapport(List.of(
                new com.qualiapproche.evaluation.dto.RubriqueRapportDto("Points faibles globaux", "Archivage tardif.")));

        String word = texte(documents.rapportEnDocument(audit.getId(), RenduDocument.Format.WORD).contenu());

        assertThat(word).contains("Archivage tardif.");
        assertThat(word.indexOf(". Points faibles globaux")).isPositive().isLessThan(word.indexOf(". Recommandations"));
    }

    @Test
    @DisplayName("Plan : organisme et cartouche de validation avec version, statut, révision et partage")
    void le_plan_porte_l_organisme_et_son_cartouche() throws Exception {
        String texte = texte(documents.planEnDocument(audit.getId(), RenduDocument.Format.WORD).contenu());

        assertThat(texte).contains("Agence Burkinabè de Normalisation", "Validation du plan", "Validé et partagé",
                "30/10/2026 09:00 par Awa Traoré", "31/10/2026 14:00");
    }

    @Test
    @DisplayName("Sans réglages d'organisme lisibles, les exports partent quand même, en PDF comme en Word")
    void sans_organisme_les_exports_partent() throws Exception {
        when(organisme.enTete()).thenReturn(null);

        byte[] pdf = documents.rapportEnDocument(audit.getId(), RenduDocument.Format.PDF).contenu();
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(texte(documents.planEnDocument(audit.getId(), RenduDocument.Format.WORD).contenu()))
                .contains("PLAN D'AUDIT");
    }
}
