package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.client.ReferentielClient;
import com.qualiapproche.contexte.dto.ContenuSynthese;
import com.qualiapproche.contexte.dto.FichierExporte;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Synthese;
import com.qualiapproche.contexte.enumeration.FormatExport;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.RenduDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class DocumentsDesEnjeuxTest {

    private final MiseEnPage miseEnPage = new MiseEnPage(new RenduDocument(), mock(ReferentielClient.class));
    private final Enjeu enjeu = Fiches.evalue(Priorite.HAUTE);

    private ModeleDeDocument registre(boolean complet) {
        return DocumentsDesEnjeux.registre(List.of(enjeu), Map.of(), Map.of(), complet,
                List.of(DocumentsDesEnjeux.parametres(Map.of("priorité", "Haute"), 1, "Awa Traoré")), null);
    }

    @Test
    @DisplayName("Le registre se rend en PDF paysage et en Excel, avec les filtres appliqués")
    void registre() {
        FichierExporte pdf = miseEnPage.rendre(registre(false), FormatExport.PDF, "registre", true);
        FichierExporte excel = miseEnPage.rendre(registre(true), FormatExport.XLSX, "registre", true);

        assertThat(new String(pdf.contenu(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        assertThat(excel.nom()).isEqualTo("registre.xlsx");
        assertThat(excel.contenu()).isNotEmpty();
        assertThat(registre(true).sections()).last().satisfies(s -> {
            assertThat(s.titre()).isEqualTo("Paramètres de l'export");
            assertThat(s.tableau().lignes()).contains(List.of("Filtre : priorité", "Haute"));
        });
    }

    @Test
    @DisplayName("La synthèse figée se rend en PDF et en Word, à la date où elle a été figée")
    void synthese() {
        Synthese s = new Synthese();
        s.setReference("SRD-2026-01");
        s.setCreatedAt(LocalDateTime.of(2026, 6, 30, 10, 0));
        ContenuSynthese contenu = new ContenuSynthese(LocalDate.of(2025, 7, 1), LocalDate.of(2026, 6, 30),
                List.of(new ContenuSynthese.Ligne("ENJ-2026-001", "Facturation", "Externe", "Pertinent", "Haute", LocalDate.of(2026, 1, 5), null)),
                List.of(), List.of(), List.of(), null, List.of(), true,
                new ContenuSynthese.Plans(2, 1, 0, BigDecimal.TEN, BigDecimal.ONE, List.of()), null);
        ModeleDeDocument document = DocumentsDesEnjeux.synthese(s, contenu, null);

        assertThat(document.mentions()).isEqualTo("Figée le 30/06/2026");
        assertThat(miseEnPage.rendre(document, FormatExport.PDF, "s", false).contenu()).isNotEmpty();
        assertThat(miseEnPage.rendre(document, FormatExport.WORD, "s", false).contenu()).isNotEmpty();
    }
}
