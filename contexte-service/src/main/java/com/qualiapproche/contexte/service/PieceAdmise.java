package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.utils.Saisie;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

/** Les pièces que le module reçoit (RG-ENJ-110) : moins de formats que la plateforme, et un contenu conforme à l'extension. */
final class PieceAdmise {

    static final long TAILLE_MAX = 20L * 1024 * 1024;

    private static final byte[] ZIP = {'P', 'K', 3, 4};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    /** Un document Office récent est une archive : ses premiers octets sont ceux d'un zip. */
    private static final Map<String, byte[]> SIGNATURES = Map.of(
            "pdf", new byte[] {'%', 'P', 'D', 'F'},
            "docx", ZIP, "xlsx", ZIP, "pptx", ZIP,
            "png", new byte[] {(byte) 0x89, 'P', 'N', 'G'},
            "jpg", JPEG, "jpeg", JPEG);

    private PieceAdmise() {
    }

    static void verifier(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw Saisie.refus("Aucun fichier n'a été transmis.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw Saisie.refus("La pièce dépasse 20 Mo : compressez-la ou découpez-la avant de la déposer.");
        }
        String nom = fichier.getOriginalFilename() == null ? "" : fichier.getOriginalFilename();
        byte[] signature = SIGNATURES.get(nom.substring(nom.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
        if (signature == null) {
            throw Saisie.refus("Ce format n'est pas admis : déposez un fichier PDF, DOCX, XLSX, PPTX, PNG ou JPG.");
        }
        try (InputStream contenu = fichier.getInputStream()) {
            if (!Arrays.equals(contenu.readNBytes(signature.length), signature)) {
                throw Saisie.refus("Le contenu de « " + nom + " » ne correspond pas à son extension.");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Fichier « " + nom + " » illisible", e);
        }
    }
}
