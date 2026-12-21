package com.qualiapproche.storage;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Le rendu d'un {@link ModeleDeDocument} en classeur Excel (.xlsx), pour qui veut retravailler les
 * chiffres : une première feuille reprend le titre, l'en-tête et les paragraphes ; chaque tableau
 * du document devient ensuite sa propre feuille, avec sa ligne d'en-tête figée et filtrable.
 *
 * <p>À part de {@link RenduDocument} : les formats PDF et Word de celui-ci sont enregistrés par
 * d'autres services, qui n'ont pas à proposer un classeur.</p>
 */
public final class RenduTableur {

    /** Type MIME d'un classeur .xlsx. */
    public static final String TYPE_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    public static final String EXTENSION = "xlsx";
    private static final int NOM_FEUILLE_MAX = 31;
    private static final int LARGEUR_MAX = 80;

    private RenduTableur() {
    }

    /** @throws RenduDocumentException si le classeur ne peut pas être écrit */
    public static byte[] rendre(ModeleDeDocument document) {
        try (XSSFWorkbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            CellStyle gras = classeur.createCellStyle();
            Font police = classeur.createFont();
            police.setBold(true);
            gras.setFont(police);
            CellStyle entete = classeur.createCellStyle();
            entete.cloneStyleFrom(gras);
            entete.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            entete.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle texte = classeur.createCellStyle();
            texte.setWrapText(true);

            Set<String> noms = new HashSet<>();
            Sheet garde = classeur.createSheet(nom("Document", noms));
            int ligne = 0;
            ligne = ecrire(garde, ligne, gras, document.titre());
            if (document.enTete() != null) {
                ligne = ecrire(garde, ligne, null, document.enTete().organisation());
            }
            ligne = ecrire(garde, ligne, null, document.sousTitre());
            ligne = ecrire(garde, ligne, null, document.reference() == null ? null : "Réf. " + document.reference());
            ligne = ecrire(garde, ligne, null, document.mentions());
            for (ModeleDeDocument.Section section : document.sections()) {
                ligne++;
                ligne = ecrire(garde, ligne, gras, section.titre());
                for (String paragraphe : section.paragraphes()) {
                    ligne = ecrire(garde, ligne, texte, paragraphe);
                }
                if (section.tableau() != null) {
                    ligne = ecrire(garde, ligne, null, "→ feuille « " + nom(section.titre(), new HashSet<>(noms)) + " »");
                    feuille(classeur, nom(section.titre(), noms), section.tableau(), entete);
                }
            }
            garde.setColumnWidth(0, LARGEUR_MAX * 256);
            classeur.write(sortie);
            return sortie.toByteArray();
        } catch (Exception e) {
            throw new RenduDocumentException("Le classeur n'a pas pu être écrit.", e);
        }
    }

    private static void feuille(XSSFWorkbook classeur, String nom, ModeleDeDocument.Tableau tableau, CellStyle entete) {
        Sheet feuille = classeur.createSheet(nom);
        Row titres = feuille.createRow(0);
        List<String> entetes = tableau.entetes();
        for (int c = 0; c < entetes.size(); c++) {
            titres.createCell(c).setCellValue(entetes.get(c));
            titres.getCell(c).setCellStyle(entete);
        }
        int[] largeurs = new int[entetes.size()];
        for (int c = 0; c < entetes.size(); c++) {
            largeurs[c] = entetes.get(c) == null ? 0 : entetes.get(c).length();
        }
        int r = 1;
        for (List<String> valeurs : tableau.lignes()) {
            Row ligne = feuille.createRow(r++);
            for (int c = 0; c < valeurs.size() && c < entetes.size(); c++) {
                String valeur = valeurs.get(c);
                if (valeur == null) {
                    continue;
                }
                if (valeur.matches("-?\\d{1,15}")) {
                    ligne.createCell(c).setCellValue(Long.parseLong(valeur));
                } else {
                    ligne.createCell(c).setCellValue(valeur);
                }
                largeurs[c] = Math.max(largeurs[c], valeur.length());
            }
        }
        for (int c = 0; c < entetes.size(); c++) {
            feuille.setColumnWidth(c, Math.min(Math.max(largeurs[c] + 2, 8), LARGEUR_MAX) * 256);
        }
        feuille.createFreezePane(0, 1);
        if (!tableau.lignes().isEmpty() && !entetes.isEmpty()) {
            feuille.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0, tableau.lignes().size(), 0,
                    entetes.size() - 1));
        }
    }

    private static int ecrire(Sheet feuille, int ligne, CellStyle style, String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return ligne;
        }
        Row row = feuille.createRow(ligne);
        row.createCell(0).setCellValue(valeur.strip());
        if (style != null) {
            row.getCell(0).setCellStyle(style);
        }
        return ligne + 1;
    }

    /** Un nom de feuille valide et unique : 31 caractères au plus, sans caractère interdit. */
    private static String nom(String titre, Set<String> pris) {
        String base = WorkbookUtil.createSafeSheetName(titre == null || titre.isBlank() ? "Feuille" : titre.strip());
        if (base.length() > NOM_FEUILLE_MAX - 3) {
            base = base.substring(0, NOM_FEUILLE_MAX - 3);
        }
        String nom = base;
        for (int i = 2; !pris.add(nom.toLowerCase()); i++) {
            nom = base + " " + i;
        }
        return nom;
    }
}
