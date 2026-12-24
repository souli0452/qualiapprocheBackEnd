package com.qualiapproche.contexte.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PieceAdmiseTest {

    private static MockMultipartFile fichier(String nom, String contenu) {
        return new MockMultipartFile("fichier", nom, null, contenu.getBytes(StandardCharsets.ISO_8859_1));
    }

    @Test
    @DisplayName("Seuls les formats du dossier passent, et un contenu ne se déguise pas (RG-ENJ-110)")
    void formats() {
        assertThatCode(() -> PieceAdmise.verifier(fichier("Preuve.PDF", "%PDF-1.7"))).doesNotThrowAnyException();
        assertThatCode(() -> PieceAdmise.verifier(fichier("bilan.xlsx", "PK\u0003\u0004..."))).doesNotThrowAnyException();
        assertThatThrownBy(() -> PieceAdmise.verifier(fichier("lot.zip", "PK\u0003\u0004"))).hasMessageContaining("format");
        assertThatThrownBy(() -> PieceAdmise.verifier(fichier("pdf", ""))).hasMessageContaining("Aucun fichier");
        assertThatThrownBy(() -> PieceAdmise.verifier(fichier("preuve.pdf", "MZ..."))).hasMessageContaining("extension");
    }

    @Test
    @DisplayName("Une pièce de plus de 20 Mo est refusée")
    void taille() {
        assertThatThrownBy(() -> PieceAdmise.verifier(new MockMultipartFile("f", "a.pdf", null, new byte[(int) PieceAdmise.TAILLE_MAX + 1])))
                .hasMessageContaining("20 Mo");
    }
}
