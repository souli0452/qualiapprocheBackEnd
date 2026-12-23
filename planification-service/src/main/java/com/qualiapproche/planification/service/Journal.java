package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.JournalPilotage;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Le journal du pilotage (UC-25) : chaque création, chaque champ modifié, chaque désactivation y
 * laisse une ligne, dans la transaction de l'acte — l'acte annulé, la ligne l'est aussi.
 */
@Service
@RequiredArgsConstructor
public class Journal {

    private final JournalPilotageRepository depot;

    /** L'objet sur lequel porte l'action. */
    public record Objet(String type, UUID id, String code, UUID structureId, UUID directionId) {
    }

    public void creation(Objet objet) {
        depot.save(ligne(objet, ActionJournal.CREATION, null, null, null));
    }

    /** Une ligne par champ changé entre les deux relevés ; rien si rien n'a changé. */
    public void modifications(Objet objet, Map<String, Object> avant, Map<String, Object> apres) {
        List<JournalPilotage> lignes = new ArrayList<>();
        apres.forEach((champ, nouvelle) -> {
            Object ancienne = avant.get(champ);
            if (!Objects.equals(texte(ancienne), texte(nouvelle))) {
                lignes.add(ligne(objet, ActionJournal.MODIFICATION, champ, texte(ancienne), texte(nouvelle)));
            }
        });
        if (!lignes.isEmpty()) {
            depot.saveAll(lignes);
        }
    }

    public void action(Objet objet, ActionJournal action, String champ, Object ancienne, Object nouvelle) {
        depot.save(ligne(objet, action, champ, texte(ancienne), texte(nouvelle)));
    }

    private static JournalPilotage ligne(Objet objet, ActionJournal action, String champ, String ancienne, String nouvelle) {
        JournalPilotage ligne = JournalPilotage.builder()
                .structureId(objet.structureId())
                .entiteType(objet.type())
                .entiteId(objet.id())
                .entiteCode(objet.code())
                .action(action)
                .champ(champ)
                .ancienneValeur(ancienne)
                .nouvelleValeur(nouvelle)
                .build();
        ligne.setDirectionId(objet.directionId());
        return ligne;
    }

    private static String texte(Object valeur) {
        return valeur == null ? null : valeur.toString();
    }
}
