package com.qualiapproche.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les contenus de courriel livrés avec le produit : {@code modeles-courriel/<code>.json}, un par
 * modèle d'étape. Ils sont posés en base au premier démarrage, et servent à rétablir un modèle
 * dans sa version d'origine depuis l'écran d'administration.
 *
 * <p>Ce sont des données, pas du code : corriger un texte livré revient à modifier un fichier JSON.</p>
 */
@Slf4j
@Component
public class ContenusLivres {

    static final String DOSSIER = "modeles-courriel/";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Map<String, Optional<ContenuDeCourriel>> lus = new ConcurrentHashMap<>();

    /** Le contenu livré pour ce code, ou rien si le produit n'en livre pas. */
    public Optional<ContenuDeCourriel> pour(String code) {
        if (code == null || code.isBlank() || !code.matches("[A-Za-z0-9_-]+")) {
            return Optional.empty();
        }
        return lus.computeIfAbsent(code, ContenusLivres::lire);
    }

    private static Optional<ContenuDeCourriel> lire(String code) {
        ClassPathResource fichier = new ClassPathResource(DOSSIER + code + ".json");
        if (!fichier.exists()) {
            return Optional.empty();
        }
        try {
            return Optional.of(JSON.readValue(
                    StreamUtils.copyToString(fichier.getInputStream(), StandardCharsets.UTF_8), ContenuDeCourriel.class));
        } catch (Exception e) {
            log.error("Contenu livré « {} » illisible : {}", code, e.getMessage());
            return Optional.empty();
        }
    }
}
