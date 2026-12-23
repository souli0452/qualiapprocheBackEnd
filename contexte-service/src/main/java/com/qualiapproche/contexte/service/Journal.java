package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.LigneDeJournalDto;
import com.qualiapproche.contexte.entities.LigneDeJournal;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.repository.JournalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Chaque acte laisse sa ligne dans la transaction de l'acte : l'acte annulé, la ligne l'est aussi. */
@Service
@RequiredArgsConstructor
public class Journal {

    private final JournalRepository depot;

    /** L'objet sur lequel porte l'action. */
    public record Objet(String type, UUID id, String code, UUID directionId) {
    }

    /** Une ligne par champ changé entre les deux relevés ; rien si rien n'a changé. */
    public void modifications(Objet objet, Map<String, Object> avant, Map<String, Object> apres) {
        apres.forEach((champ, nouvelle) -> {
            if (!Objects.equals(texte(avant.get(champ)), texte(nouvelle))) {
                action(objet, ActionJournal.MODIFICATION, champ, avant.get(champ), nouvelle);
            }
        });
    }

    public void action(Objet objet, ActionJournal action, String champ, Object ancienne, Object nouvelle) {
        LigneDeJournal ligne = new LigneDeJournal();
        ligne.setDirectionId(objet.directionId());
        ligne.setEntiteType(objet.type());
        ligne.setEntiteId(objet.id());
        ligne.setEntiteCode(objet.code());
        ligne.setAction(action);
        ligne.setChamp(champ);
        ligne.setAncienneValeur(texte(ancienne));
        ligne.setNouvelleValeur(texte(nouvelle));
        depot.save(ligne);
    }

    @Transactional(readOnly = true)
    public List<LigneDeJournalDto> de(UUID directionId, UUID entiteId) {
        return depot.findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(directionId, entiteId).stream()
                .map(LigneDeJournalDto::de).toList();
    }

    private static String texte(Object valeur) {
        return valeur == null ? null : valeur.toString();
    }
}
