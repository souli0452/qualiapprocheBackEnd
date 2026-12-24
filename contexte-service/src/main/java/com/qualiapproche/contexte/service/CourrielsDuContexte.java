package com.qualiapproche.contexte.service;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.contexte.messagerie.MessageSortant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Les courriels de ce qui n'a pas de circuit : la déclaration climat et les synthèses. */
@Component
@RequiredArgsConstructor
public class CourrielsDuContexte {

    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    /** Le courriel porte lui-même tout ce qu'il dit : le moteur ne connaît pas ces dossiers. */
    void demander(String modele, String typeRessource, UUID id, String destinataires, UUID directionId, Map<String, String> valeurs) {
        Map<String, String> remplies = new LinkedHashMap<>(valeurs);
        remplies.values().removeIf(v -> v == null || v.isBlank());
        boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                DemandeDeCourriel.builder().modele(modele).typeRessource(typeRessource).ressourceId(id)
                        .destinataires(destinataires).structureId(directionId.toString()).valeurs(remplies).build());
    }
}
