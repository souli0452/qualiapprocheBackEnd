package com.qualiapproche.planification.enumeration;

import com.qualiapproche.storage.RenduDocument;
import com.qualiapproche.storage.RenduTableur;

/** Les formats d'export des rapports du module (US-41). */
public enum FormatRapport {
    PDF("application/pdf", "pdf"),
    WORD("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
    EXCEL(RenduTableur.TYPE_MIME, RenduTableur.EXTENSION);

    private final String typeMime;
    private final String extension;

    FormatRapport(String typeMime, String extension) {
        this.typeMime = typeMime;
        this.extension = extension;
    }

    public String typeMime() {
        return typeMime;
    }

    public String extension() {
        return extension;
    }

    /** Le format du rendu PDF/Word ; nul pour le classeur. */
    public RenduDocument.Format document() {
        return switch (this) {
            case PDF -> RenduDocument.Format.PDF;
            case WORD -> RenduDocument.Format.WORD;
            default -> null;
        };
    }
}
