package com.qualiapproche.storage;

import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Un même document rendu dans les deux formats que proposent les écrans. */
class RenduDocumentTest {

    private final RenduDocument rendu = new RenduDocument();

    private final ModeleDeDocument document = new ModeleDeDocument("RAPPORT D'AUDIT", "QS-RAP-2026-001",
            "AUD-2026-012 — Gestion documentaire", List.of(
            ModeleDeDocument.Section.texte("Objectifs de l'audit", "Vérifier la conformité §7.5 & <traçabilité>."),
            ModeleDeDocument.Section.tableau("Synthèse quantitative des constats par nature",
                    List.of("Nature du constat", "Nombre"),
                    List.of(List.of("Non-conformité mineure", "1"), List.of("Point fort", "2")), "Aucun constat."),
            ModeleDeDocument.Section.tableau("Signatures", List.of("Signataire"), List.of(), "Pas encore envoyé.")));

    @Test
    @DisplayName("Le document rendu au format PDF est bien un PDF")
    void le_pdf_est_un_pdf() {
        byte[] pdf = rendu.rendre(document, RenduDocument.Format.PDF);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    @Test
    @DisplayName("Le document Word se relit et porte les sections numérotées et le tableau")
    void le_word_se_relit_et_porte_les_sections_numerotees_et_le_tableau() throws Exception {
        byte[] docx = rendu.rendre(document, RenduDocument.Format.WORD);
        try (XWPFDocument relu = new XWPFDocument(new ByteArrayInputStream(docx));
             XWPFWordExtractor texte = new XWPFWordExtractor(relu)) {
            assertThat(texte.getText()).contains("RAPPORT D'AUDIT", "1. Objectifs de l'audit", "<traçabilité>",
                    "Non-conformité mineure", "3. Signatures", "Pas encore envoyé.");
            assertThat(relu.getTables()).hasSize(1);
        }
    }

    @Test
    @DisplayName("Le pied de page porte version, date d'édition et confidentialité, en PDF comme en Word")
    void le_pied_de_page_porte_les_mentions() throws Exception {
        ModeleDeDocument avecMentions = new ModeleDeDocument(document.titre(), document.reference(), document.sousTitre(),
                document.sections(), "Version 2 · édité le 19/10/2026 · Document interne — diffusion restreinte");

        byte[] pdf = rendu.rendre(avecMentions, RenduDocument.Format.PDF);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (org.apache.pdfbox.pdmodel.PDDocument lu = org.apache.pdfbox.pdmodel.PDDocument.load(pdf)) {
            String texte = new org.apache.pdfbox.text.PDFTextStripper().getText(lu);
            assertThat(texte).contains("Version 2", "diffusion restreinte", "Page 1 / ");
        }

        byte[] docx = rendu.rendre(avecMentions, RenduDocument.Format.WORD);
        try (XWPFDocument relu = new XWPFDocument(new ByteArrayInputStream(docx))) {
            assertThat(relu.getFooterList()).anySatisfy(f -> assertThat(f.getText()).contains("Version 2"));
        }
    }

    /** Un vrai PNG de 60 × 30 points, en data URI comme le chargeur de logo le rend. */
    private static String logoPng() throws Exception {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(60, 30, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.io.ByteArrayOutputStream octets = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", octets);
        return "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(octets.toByteArray());
    }

    private ModeleDeDocument documentComplet() throws Exception {
        List<List<String>> lignes = new java.util.ArrayList<>();
        for (int i = 1; i <= 80; i++) {
            lignes.add(List.of("8.5." + i + " Maîtrise des enregistrements", "Non-conformité mineure",
                    "Les registres ne sont pas complétés le jour même ; trois relevés manquent sur la période.",
                    "Awa Traoré", "24/11/2026", "NFQT-DOC-2026-0000" + i));
        }
        return new ModeleDeDocument("RAPPORT D'AUDIT", "ABMAQ-RAP-2026-010", "AUD-2026-012 — Gestion documentaire",
                List.of(ModeleDeDocument.Section.tableau("Détail des constats publiés",
                        List.of("Point / critère", "Nature", "Observation", "Auditeur", "Date", "Fiche NC"), lignes,
                        "Aucun constat.", List.of(18, 13, 33, 12, 10, 14))),
                "Version signée · édité le 25/11/2026",
                new ModeleDeDocument.EnTete("Agence Burkinabè de Normalisation", "01 BP 1234 Ouagadougou",
                        "qualite@abnorm.bf", "+226 25 00 00 00", logoPng()),
                new ModeleDeDocument.Cartouche("Approbation du rapport", new ModeleDeDocument.Tableau(
                        List.of("Titre", "Nom", "Fonction", "Statut", "Date"),
                        List.of(List.of("Rédigé par", "Awa Traoré", "Responsable d'équipe", "Signé", "24/11/2026 10:00"),
                                List.of("Approuvé par", "Issa Kaboré", "Directeur qualité", "En attente", "—")))));
    }

    @Test
    @DisplayName("PDF : en-tête de l'organisme, cartouche, et en-têtes de tableau répétés sur chaque page")
    void le_pdf_porte_l_organisme_le_cartouche_et_repete_les_en_tetes() throws Exception {
        byte[] pdf = rendu.rendre(documentComplet(), RenduDocument.Format.PDF);

        try (org.apache.pdfbox.pdmodel.PDDocument lu = org.apache.pdfbox.pdmodel.PDDocument.load(pdf)) {
            assertThat(lu.getNumberOfPages()).isGreaterThan(1);
            String texte = new org.apache.pdfbox.text.PDFTextStripper().getText(lu);
            assertThat(texte).contains("Agence Burkinabè de Normalisation", "01 BP 1234 Ouagadougou",
                    "Tél. +226 25 00 00 00", "qualite@abnorm.bf", "APPROBATION DU RAPPORT", "Rédigé par", "Approuvé par");
            // L'en-tête du tableau revient sur chaque page qu'il occupe.
            int pages = lu.getNumberOfPages();
            long repetitions = texte.lines().filter(l -> l.contains("Point / critère")).count();
            assertThat(repetitions).isGreaterThanOrEqualTo(pages - 1);
            // Le logo est incorporé.
            assertThat(lu.getPage(0).getResources().getXObjectNames()).isNotEmpty();
        }
    }

    @Test
    @DisplayName("Word : logo, organisme, cartouche, en-tête de tableau répété, lignes insécables, numéro de page")
    void le_word_porte_l_organisme_et_la_mise_en_page() throws Exception {
        byte[] docx = rendu.rendre(documentComplet(), RenduDocument.Format.WORD);

        try (XWPFDocument relu = new XWPFDocument(new ByteArrayInputStream(docx));
             XWPFWordExtractor texte = new XWPFWordExtractor(relu)) {
            assertThat(texte.getText()).contains("Agence Burkinabè de Normalisation", "Approbation du rapport",
                    "Rédigé par", "1. Détail des constats publiés");
            assertThat(relu.getAllPictures()).hasSize(1);
            assertThat(relu.getTables()).hasSize(2);
            org.apache.poi.xwpf.usermodel.XWPFTable constats = relu.getTables().get(1);
            assertThat(constats.getRow(0).isRepeatHeader()).isTrue();
            assertThat(constats.getRow(5).isCantSplitRow()).isTrue();
            // La colonne Observation est la plus large, la Date ne s'écrase plus.
            assertThat(constats.getRow(0).getCell(2).getWidth()).isGreaterThan(constats.getRow(0).getCell(4).getWidth());
            assertThat(relu.getFooterList()).anySatisfy(f -> assertThat(f.getParagraphs().get(0).getCTP().xmlText()).contains("PAGE"));
        }
    }

    @Test
    @DisplayName("Page de garde : les sections commencent en page 2, en PDF comme en Word")
    void la_page_de_garde_reste_seule() throws Exception {
        ModeleDeDocument garde = documentComplet().avecPageDeGarde();

        byte[] pdf = rendu.rendre(garde, RenduDocument.Format.PDF);
        try (org.apache.pdfbox.pdmodel.PDDocument lu = org.apache.pdfbox.pdmodel.PDDocument.load(pdf)) {
            org.apache.pdfbox.text.PDFTextStripper lecteur = new org.apache.pdfbox.text.PDFTextStripper();
            lecteur.setEndPage(1);
            assertThat(lecteur.getText(lu)).contains("RAPPORT D'AUDIT", "APPROBATION DU RAPPORT")
                    .doesNotContain("1. Détail des constats publiés");
        }

        byte[] docx = rendu.rendre(garde, RenduDocument.Format.WORD);
        try (XWPFDocument relu = new XWPFDocument(new ByteArrayInputStream(docx))) {
            assertThat(relu.getParagraphs()).filteredOn(org.apache.poi.xwpf.usermodel.XWPFParagraph::isPageBreak)
                    .singleElement().satisfies(p -> assertThat(p.getText()).startsWith("1. "));
        }
    }

    @Test
    @DisplayName("Graphique : l'anneau et sa légende au-dessus du tableau, en PDF comme en Word")
    void le_graphique_accompagne_son_tableau() throws Exception {
        ModeleDeDocument.Section synthese = ModeleDeDocument.Section.tableau("Synthèse", List.of("Nature", "Nombre"),
                List.of(List.of("Conformité", "1"), List.of("Observation", "2")), "Aucun constat.");
        ModeleDeDocument avec = new ModeleDeDocument("RAPPORT D'AUDIT", "R1", "Achats", List.of(synthese.avecGraphique(
                new Graphique(List.of(new Graphique.Part("Conformité", 1, "#2bd14b"),
                        new Graphique.Part("Observation", 2, "rouge"), new Graphique.Part("Vide", 0, null))))));

        byte[] pdf = rendu.rendre(avec, RenduDocument.Format.PDF);
        try (org.apache.pdfbox.pdmodel.PDDocument lu = org.apache.pdfbox.pdmodel.PDDocument.load(pdf)) {
            assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(lu))
                    .contains("Conformité : 1 (33 %)", "Observation : 2 (67 %)").doesNotContain("Vide");
            assertThat(lu.getPage(0).getResources().getXObjectNames()).isNotEmpty();
        }
        byte[] docx = rendu.rendre(avec, RenduDocument.Format.WORD);
        try (XWPFDocument relu = new XWPFDocument(new ByteArrayInputStream(docx));
             XWPFWordExtractor texte = new XWPFWordExtractor(relu)) {
            assertThat(relu.getAllPictures()).hasSize(1);
            assertThat(texte.getText()).contains("Observation : 2 (67 %)");
        }
        assertThat(synthese.avecGraphique(new Graphique(List.of()))).isSameAs(synthese);
    }

    @Test
    @DisplayName("Sans en-tête ni cartouche, le document se rend comme avant")
    void sans_en_tete_ni_cartouche() throws Exception {
        byte[] pdf = rendu.rendre(document, RenduDocument.Format.PDF);
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        byte[] docx = rendu.rendre(document, RenduDocument.Format.WORD);
        try (XWPFDocument relu = new XWPFDocument(new ByteArrayInputStream(docx))) {
            assertThat(relu.getAllPictures()).isEmpty();
        }
    }
}
