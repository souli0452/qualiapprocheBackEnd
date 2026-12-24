package com.qualiapproche.contexte.service;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.client.ReferentielClient;
import com.qualiapproche.contexte.dto.FichierExporte;
import com.qualiapproche.contexte.enumeration.FormatExport;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.RenduDocument;
import com.qualiapproche.storage.RenduTableur;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/** Rend un document du module dans le format demandé, à l'en-tête de l'organisme. */
@Slf4j
@Component
@RequiredArgsConstructor
public class MiseEnPage {

    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private final RenduDocument rendu;
    private final ReferentielClient referentiel;

    FichierExporte rendre(ModeleDeDocument document, FormatExport format, String nom, boolean paysage) {
        byte[] contenu = switch (format) {
            case XLSX -> RenduTableur.rendre(document);
            case PDF -> rendu.rendre(document, RenduDocument.Format.PDF, paysage);
            case WORD -> rendu.rendre(document, RenduDocument.Format.WORD, paysage);
        };
        return new FichierExporte(nom + "." + format.extension(), format.typeMime(), contenu);
    }

    /** « Édité le … par … », au pied de chaque page. */
    static String mentions() {
        String auteur = SecurityUtils.getAuteurNom();
        return "Édité le " + LocalDateTime.now().format(MOMENT) + (auteur == null ? "" : " par " + auteur);
    }

    /** L'en-tête de la direction, ou rien si le référentiel ne répond pas : le document reste lisible sans. */
    ModeleDeDocument.EnTete enTete(UUID directionId) {
        try {
            StructureDto direction = referentiel.structure(directionId);
            return direction == null ? null
                    : new ModeleDeDocument.EnTete(direction.getLibelleLong(), null, direction.getEmail(), null, null);
        } catch (RuntimeException e) {
            log.warn("En-tête de la direction {} non relevé : {}", directionId, e.getMessage());
            return null;
        }
    }
}
