package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ArchivageSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 2000)
        String motif) {
}
