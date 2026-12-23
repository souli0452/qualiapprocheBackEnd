package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.MaitriseDto;
import com.qualiapproche.planification.enumeration.ModeleRapport;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.RenduDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Le tableau de bord mis en document (UC-07) : les zones du contenu choisi, rendues en PDF et en Word. */
class DocumentDuTableauDeBordTest {

    private static ModeleDeDocument document(BigDecimal indice, ModeleRapport modele, MaitriseDto maitrise) {
        return DocumentDuTableauDeBord.composer(TableauxDeTest.tableau(indice), maitrise, modele, null, LocalDate.of(2026, 11, 20));
    }

    @Test
    @DisplayName("La synthèse reprend Z1 à Z4 ; le contenu « Indicateurs », Z1, Z5 et Z6")
    void zones_du_contenu() {
        assertThat(document(new BigDecimal("80"), ModeleRapport.SYNTHESE, null).sections())
                .extracting(ModeleDeDocument.Section::titre)
                .containsExactly("Identification et indice de performance", "Synthèse", "Alertes de pilotage", "Objectifs");
        assertThat(document(new BigDecimal("80"), ModeleRapport.INDICATEURS, null).sections())
                .extracting(ModeleDeDocument.Section::titre)
                .containsExactly("Identification et indice de performance", "Indicateurs", "Évolution de l'indice",
                        "Valeurs validées des indicateurs");
    }

    @Test
    @DisplayName("Sans indice publié, le document dit « mesure partielle »")
    void mesure_partielle() {
        assertThat(document(null, ModeleRapport.SYNTHESE, null).sections().get(0).paragraphes())
                .anySatisfy(p -> assertThat(p).contains("mesure partielle").contains("minimum 50 %"));
    }

    @Test
    @DisplayName("Le rendu de lib-storage produit un vrai PDF et un vrai fichier Word")
    void rendu_pdf_et_word() {
        ModeleDeDocument complet = document(new BigDecimal("80"), ModeleRapport.COMPLET, null);
        RenduDocument rendu = new RenduDocument();

        byte[] pdf = rendu.rendre(complet, RenduDocument.Format.PDF);
        byte[] word = rendu.rendre(complet, RenduDocument.Format.WORD);

        assertThat(new String(pdf, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        assertThat(new String(word, 0, 2, StandardCharsets.US_ASCII)).isEqualTo("PK");
    }
}
