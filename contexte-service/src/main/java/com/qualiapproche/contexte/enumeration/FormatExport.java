package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.storage.RenduDocument;
import com.qualiapproche.storage.RenduTableur;

public enum FormatExport {
    XLSX(RenduTableur.TYPE_MIME, RenduTableur.EXTENSION),
    PDF(RenduDocument.Format.PDF.typeMime(), RenduDocument.Format.PDF.extension()),
    WORD(RenduDocument.Format.WORD.typeMime(), RenduDocument.Format.WORD.extension());

    private final String typeMime;
    private final String extension;

    FormatExport(String typeMime, String extension) {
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
