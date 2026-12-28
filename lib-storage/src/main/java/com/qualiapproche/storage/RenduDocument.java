package com.qualiapproche.storage;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * Le rendu d'un {@link ModeleDeDocument} en PDF ou en Word (.docx).
 *
 * <p>Le moteur de gabarits est le sien, et non celui du service hôte : le gabarit vit dans ce
 * jar, et le réglage Thymeleaf de l'hôte — préfixe, cache, gabarits de courriel — n'a pas à le
 * connaître. Câblé par {@link RenduDocumentAutoConfiguration} quand l'hôte porte les bibliothèques
 * de rendu.</p>
 */
@Slf4j
public class RenduDocument {

    /** Les deux formats que proposent les écrans « Télécharger en PDF » et « Télécharger en Word ». */
    public enum Format {
        PDF("application/pdf", "pdf"),
        WORD("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx");

        private final String typeMime;
        private final String extension;

        Format(String typeMime, String extension) {
            this.typeMime = typeMime;
            this.extension = extension;
        }

        public String typeMime() {
            return typeMime;
        }

        public String extension() {
            return extension;
        }
    }

    private static final String GABARIT = "rendu-document";

    private final SpringTemplateEngine moteur;

    public RenduDocument() {
        ClassLoaderTemplateResolver gabarits = new ClassLoaderTemplateResolver();
        gabarits.setPrefix("templates/");
        gabarits.setSuffix(".html");
        gabarits.setTemplateMode("HTML");
        gabarits.setCharacterEncoding("UTF-8");
        // SpEL et non OGNL : le moteur simple lèverait NoClassDefFoundError chez l'hôte.
        moteur = new SpringTemplateEngine();
        moteur.setTemplateResolver(gabarits);
    }

    /** @throws RenduDocumentException si la mise en page échoue */
    public byte[] rendre(ModeleDeDocument document, Format format) {
        return rendre(document, format, false);
    }

    /**
     * @param paysage pour un tableau aux nombreuses colonnes ; sans effet sur le Word, toujours en portrait
     * @throws RenduDocumentException si la mise en page échoue
     */
    public byte[] rendre(ModeleDeDocument document, Format format, boolean paysage) {
        return format == Format.PDF ? pdf(document, paysage) : word(document);
    }

    private byte[] pdf(ModeleDeDocument document, boolean paysage) {
        Context contexte = new Context();
        contexte.setVariable("page", paysage ? "A4 landscape" : "A4");
        contexte.setVariable("doc", document);
        String html = moteur.process(GABARIT, contexte);
        try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            PdfRendererBuilder constructeur = new PdfRendererBuilder();
            constructeur.useFastMode();
            constructeur.withHtmlContent(html, null);
            constructeur.toStream(sortie);
            constructeur.run();
            return sortie.toByteArray();
        } catch (Exception e) {
            log.error("Rendu PDF de « {} » impossible", document.titre(), e);
            throw new RenduDocumentException("Le document n'a pas pu être mis en page.", e);
        }
    }

    /** Largeur utile d'une page A4 aux marges du document, en vingtièmes de point (twips). */
    private static final int LARGEUR_UTILE = 9_640;
    /** Sur une page de garde, le blanc au-dessus du titre puis au-dessus du cartouche (twips). */
    private static final int DESCENTE_DU_TITRE = 2_800;
    private static final int DESCENTE_DU_CARTOUCHE = 1_700;
    /** Le côté de l'anneau, en points ; le même dans le gabarit du PDF. */
    private static final int COTE_DU_GRAPHIQUE = 120;
    private static final String BLEU = "1F4E79";
    private static final String GRIS_BORDURE = "C8D3DF";
    private static final String FOND_ENTETE = "E8EEF5";

    private byte[] word(ModeleDeDocument document) {
        try (XWPFDocument docx = new XWPFDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            enTete(docx, document.enTete());
            boolean garde = document.pageDeGarde();
            XWPFParagraph titre = paragraphe(docx, document.titre(), garde ? 26 : 18, true, ParagraphAlignment.CENTER);
            titre.setSpacingBefore(garde ? DESCENTE_DU_TITRE : 120);
            titre.getRuns().forEach(r -> r.setColor(BLEU));
            paragraphe(docx, document.sousTitre(), 12, false, ParagraphAlignment.CENTER);
            paragraphe(docx, "Réf. " + document.reference(), 9, false, ParagraphAlignment.CENTER)
                    .setSpacingAfter(garde ? DESCENTE_DU_CARTOUCHE : 200);
            piedDePage(docx, document);
            if (document.cartouche() != null) {
                XWPFParagraph intitule = paragraphe(docx, document.cartouche().titre(), 9, true, ParagraphAlignment.LEFT);
                intitule.getRuns().forEach(r -> r.setColor(BLEU));
                intitule.setKeepNext(true);
                tableau(docx, document.cartouche().tableau());
            }
            int numero = 1;
            for (ModeleDeDocument.Section section : document.sections()) {
                XWPFParagraph intitule = paragraphe(docx, numero++ + ". " + section.titre(), 12, true, ParagraphAlignment.LEFT);
                intitule.setKeepNext(true);
                // La page de garde reste seule : la première section ouvre la page suivante.
                intitule.setPageBreak(garde && numero == 2);
                intitule.setSpacingBefore(240);
                intitule.setSpacingAfter(80);
                intitule.setBorderBottom(org.apache.poi.xwpf.usermodel.Borders.SINGLE);
                intitule.getRuns().forEach(r -> r.setColor(BLEU));
                section.paragraphes().forEach(p -> paragraphe(docx, p, 10, false, ParagraphAlignment.LEFT));
                if (section.graphique() != null) {
                    graphique(docx, section.graphique());
                }
                if (section.tableau() != null) {
                    tableau(docx, section.tableau());
                }
            }
            docx.write(sortie);
            return sortie.toByteArray();
        } catch (Exception e) {
            log.error("Rendu Word de « {} » impossible", document.titre(), e);
            throw new RenduDocumentException("Le document n'a pas pu être mis en page.", e);
        }
    }

    /** L'anneau centré, puis sa légende : une ligne par part, précédée de sa couleur. */
    private static void graphique(XWPFDocument docx, Graphique graphique) throws Exception {
        XWPFParagraph dessin = docx.createParagraph();
        dessin.setAlignment(ParagraphAlignment.CENTER);
        dessin.setKeepNext(true);
        int cote = org.apache.poi.util.Units.toEMU(COTE_DU_GRAPHIQUE);
        dessin.createRun().addPicture(new java.io.ByteArrayInputStream(graphique.png()),
                XWPFDocument.PICTURE_TYPE_PNG, "graphique.png", cote, cote);
        for (Graphique.Legende l : graphique.legendes()) {
            XWPFParagraph p = docx.createParagraph();
            p.setAlignment(ParagraphAlignment.CENTER);
            p.setKeepNext(true);
            p.setSpacingAfter(20);
            XWPFRun puce = p.createRun();
            puce.setFontSize(10);
            puce.setColor(l.couleur().substring(1));
            puce.setText("■ ");
            XWPFRun texte = p.createRun();
            texte.setFontSize(9);
            texte.setText(l.texte());
        }
        docx.createParagraph().setSpacingAfter(40);
    }

    /** Logo, nom et coordonnées de l'organisme, en tête de la première page. */
    private static void enTete(XWPFDocument docx, ModeleDeDocument.EnTete enTete) {
        if (enTete == null || enTete.estVide()) {
            return;
        }
        XWPFParagraph p = docx.createParagraph();
        p.setAlignment(ParagraphAlignment.LEFT);
        p.setBorderBottom(org.apache.poi.xwpf.usermodel.Borders.THICK);
        byte[] logo = enTete.logo();
        if (logo != null) {
            try {
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(logo));
                if (image != null) {
                    double hauteur = 45;
                    double largeur = Math.min(120, hauteur * image.getWidth() / image.getHeight());
                    p.createRun().addPicture(new java.io.ByteArrayInputStream(logo), typeDImage(enTete.logoType()), "logo",
                            org.apache.poi.util.Units.toEMU(largeur), org.apache.poi.util.Units.toEMU(hauteur));
                    p.createRun().addTab();
                }
            } catch (Exception e) {
                // Un logo illisible laisse l'en-tête sans image : le document part quand même.
                log.warn("Logo de l'organisation non incorporé au document Word : {}", e.getMessage());
            }
        }
        if (enTete.organisation() != null && !enTete.organisation().isBlank()) {
            XWPFRun nom = p.createRun();
            nom.setBold(true);
            nom.setFontSize(12);
            nom.setColor(BLEU);
            nom.setText(enTete.organisation().strip());
        }
        for (String ligne : enTete.coordonnees()) {
            XWPFRun run = p.createRun();
            run.addBreak();
            run.setFontSize(8);
            run.setColor("4B5563");
            run.setText(ligne);
        }
    }

    private static int typeDImage(String type) {
        if (type == null) {
            return XWPFDocument.PICTURE_TYPE_PNG;
        }
        return switch (type.toLowerCase()) {
            case "image/jpeg", "image/jpg" -> XWPFDocument.PICTURE_TYPE_JPEG;
            case "image/gif" -> XWPFDocument.PICTURE_TYPE_GIF;
            case "image/bmp" -> XWPFDocument.PICTURE_TYPE_BMP;
            default -> XWPFDocument.PICTURE_TYPE_PNG;
        };
    }

    /** Les mentions à gauche et le numéro de page à droite, comme dans le PDF. */
    private static void piedDePage(XWPFDocument docx, ModeleDeDocument document) {
        org.apache.poi.xwpf.usermodel.XWPFFooter pied = docx.createFooter(org.apache.poi.wp.usermodel.HeaderFooterType.DEFAULT);
        XWPFParagraph p = pied.createParagraph();
        if (document.mentions() != null) {
            XWPFRun run = p.createRun();
            run.setFontSize(8);
            run.setColor("666666");
            run.setText(document.mentions() + "   ·   ");
        }
        XWPFRun page = p.createRun();
        page.setFontSize(8);
        page.setColor("666666");
        page.setText("Page ");
        p.getCTP().addNewFldSimple().setInstr("PAGE");
        XWPFRun sur = p.createRun();
        sur.setFontSize(8);
        sur.setColor("666666");
        sur.setText(" / ");
        p.getCTP().addNewFldSimple().setInstr("NUMPAGES");
    }

    private static XWPFParagraph paragraphe(XWPFDocument docx, String texte, int taille, boolean gras, ParagraphAlignment alignement) {
        XWPFParagraph p = docx.createParagraph();
        p.setAlignment(alignement);
        String[] lignes = (texte == null ? "" : texte).split("\n");
        XWPFRun run = p.createRun();
        run.setFontSize(taille);
        run.setBold(gras);
        for (int i = 0; i < lignes.length; i++) {
            if (i > 0) {
                run.addBreak();
            }
            run.setText(lignes[i]);
        }
        return p;
    }

    /**
     * Un tableau à la largeur de la page : colonnes à leur part, ligne d'en-tête répétée à chaque
     * page et ombrée, aucune ligne coupée entre deux pages.
     */
    private static void tableau(XWPFDocument docx, ModeleDeDocument.Tableau tableau) {
        List<String> entetes = tableau.entetes();
        List<Integer> parts = tableau.pourcentages();
        XWPFTable t = docx.createTable(tableau.lignes().size() + 1, entetes.size());
        t.setWidth("100%");
        t.setTableAlignment(org.apache.poi.xwpf.usermodel.TableRowAlign.CENTER);
        XWPFTable.XWPFBorderType trait = XWPFTable.XWPFBorderType.SINGLE;
        t.setTopBorder(trait, 4, 0, GRIS_BORDURE);
        t.setBottomBorder(trait, 4, 0, GRIS_BORDURE);
        t.setLeftBorder(trait, 4, 0, GRIS_BORDURE);
        t.setRightBorder(trait, 4, 0, GRIS_BORDURE);
        t.setInsideHBorder(trait, 4, 0, GRIS_BORDURE);
        t.setInsideVBorder(trait, 4, 0, GRIS_BORDURE);
        XWPFTableRow entete = t.getRow(0);
        entete.setRepeatHeader(true);
        entete.setCantSplitRow(true);
        remplir(entete, entetes, parts, true);
        for (int i = 0; i < tableau.lignes().size(); i++) {
            XWPFTableRow ligne = t.getRow(i + 1);
            ligne.setCantSplitRow(true);
            remplir(ligne, tableau.lignes().get(i), parts, false);
        }
        // Un paragraphe vide sépare le tableau de la section suivante : collés, Word les fusionne.
        docx.createParagraph().setSpacingAfter(60);
    }

    private static void remplir(XWPFTableRow ligne, List<String> valeurs, List<Integer> parts, boolean entete) {
        for (int i = 0; i < valeurs.size(); i++) {
            org.apache.poi.xwpf.usermodel.XWPFTableCell cellule = ligne.getCell(i);
            if (i < parts.size()) {
                cellule.setWidth(String.valueOf(LARGEUR_UTILE * parts.get(i) / 100));
            }
            if (entete) {
                cellule.setColor(FOND_ENTETE);
            }
            XWPFParagraph p = cellule.getParagraphs().get(0);
            String[] lignes = (valeurs.get(i) == null ? "—" : valeurs.get(i)).split("\n");
            XWPFRun run = p.createRun();
            run.setFontSize(9);
            run.setBold(entete);
            if (entete) {
                run.setColor(BLEU);
            }
            for (int k = 0; k < lignes.length; k++) {
                if (k > 0) {
                    run.addBreak();
                }
                run.setText(lignes[k]);
            }
        }
    }
}
