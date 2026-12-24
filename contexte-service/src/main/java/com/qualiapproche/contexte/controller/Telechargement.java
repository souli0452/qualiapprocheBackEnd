package com.qualiapproche.contexte.controller;

import com.qualiapproche.contexte.dto.FichierExporte;
import com.qualiapproche.contexte.entities.Preuve;
import com.qualiapproche.contexte.service.Preuves;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/** Rend une preuve sous son nom d'origine, ou un document exporté. */
final class Telechargement {

    private Telechargement() {
    }

    static ResponseEntity<byte[]> de(FichierExporte fichier) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(fichier.typeMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
                .body(fichier.contenu());
    }

    static ResponseEntity<InputStreamResource> de(Preuve preuve, Preuves preuves) {
        MediaType type = preuve.getType() == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(preuve.getType());
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(preuve.getNom(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(preuves.contenu(preuve)));
    }
}
