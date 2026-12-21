package com.qualiapproche.storage;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RenduTableurTest {

    @Test
    @DisplayName("Une feuille de garde, puis une feuille par tableau, avec ses lignes et ses nombres")
    void une_feuille_par_tableau() throws Exception {
        ModeleDeDocument document = new ModeleDeDocument("REGISTRE DES RISQUES", "REG-2026-12-21", "Direction X",
                List.of(ModeleDeDocument.Section.texte("Filtres", "Processus : tous"),
                        ModeleDeDocument.Section.tableau("Risques", List.of("Référence", "Score"),
                                List.of(List.of("R-2026-001", "12"), List.of("R-2026-002", "4")), "Aucun risque"),
                        ModeleDeDocument.Section.tableau("Risques", List.of("Référence"), List.of(List.of("R-1")), "—")),
                "Édité le 21/12/2026");

        byte[] xlsx = RenduTableur.rendre(document);

        try (XSSFWorkbook classeur = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertThat(classeur.getNumberOfSheets()).isEqualTo(3);
            assertThat(classeur.getSheetAt(0).getRow(0).getCell(0).getStringCellValue()).isEqualTo("REGISTRE DES RISQUES");
            Sheet risques = classeur.getSheet("Risques");
            assertThat(risques.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Référence");
            assertThat(risques.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(12d);
            assertThat(risques.getLastRowNum()).isEqualTo(2);
            assertThat(classeur.getSheet("Risques 2")).isNotNull();
        }
    }
}
