package com.qualiapproche.contexte.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.dto.ActionEnjeuDto;
import com.qualiapproche.contexte.entities.ActionContributive;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.repository.ActionContributiveRepository;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les actions qu'un enjeu cite chez un autre (RG-ENJ-163). Une action n'a qu'une origine : elle se
 * suit là-bas, et ne compte ni dans le plan, ni dans le budget, ni dans l'avancement de celui qui la cite.
 */
@Service
@RequiredArgsConstructor
public class ActionsContributivesService {

    private static final String CHAMP = "actionContributive";

    private final ActionContributiveRepository depot;
    private final ActionEnjeuRepository actions;
    private final EnjeuRepository enjeux;
    private final AccesAuxEnjeux acces;
    private final PresentationDesActions presentation;
    private final Journal journal;

    /** Les actions citées, sauf celles d'un enjeu confidentiel que l'appelant ne voit pas. */
    @Transactional(readOnly = true)
    public List<ActionEnjeuDto> liste(UUID enjeuId) {
        acces.exiger(enjeuId);
        List<UUID> citees = depot.findAllByEnjeuIdOrderByCreatedAtAsc(enjeuId).stream().map(ActionContributive::getActionId).toList();
        if (citees.isEmpty()) {
            return List.of();
        }
        List<ActionEnjeu> trouvees = actions.findAllById(citees);
        Map<UUID, Enjeu> sources = enjeux.findAllById(trouvees.stream().map(ActionEnjeu::getEnjeuId).distinct().toList()).stream()
                .filter(acces::visible).collect(Collectors.toMap(Enjeu::getId, Function.identity()));
        return presentation.toutes(trouvees.stream().filter(a -> sources.containsKey(a.getEnjeuId()))
                .sorted(Comparator.comparing(ActionEnjeu::getNumero)).toList(), sources);
    }

    @Transactional
    public List<ActionEnjeuDto> citer(UUID enjeuId, UUID actionId) {
        Enjeu enjeu = acces.exiger(enjeuId);
        acces.exigerDePouvoirPlanifier(enjeu);
        if (actionId == null) {
            throw Saisie.refus("Choisissez l'action à citer.");
        }
        ActionEnjeu action = actions.findById(actionId)
                .filter(a -> enjeu.getDirectionId().equals(a.getDirectionId()))
                .filter(a -> enjeux.findById(a.getEnjeuId()).filter(acces::visible).isPresent())
                .orElseThrow(() -> Saisie.introuvable("Aucune action ne porte cet identifiant : " + actionId));
        if (action.getEnjeuId().equals(enjeuId)) {
            throw Saisie.refus("Cette action est déjà dans le plan de cet enjeu.");
        }
        if (action.getStatut() == StatutAction.BROUILLON || action.getStatut() == StatutAction.ANNULEE) {
            throw Saisie.conflit("Seule une action engagée se cite : celle-ci est « " + action.getStatut().libelle() + " ».");
        }
        if (depot.existsByEnjeuIdAndActionId(enjeuId, actionId)) {
            throw Saisie.conflit("L'action " + action.getNumero() + " est déjà citée par cet enjeu.");
        }
        ActionContributive lien = new ActionContributive();
        lien.setDirectionId(enjeu.getDirectionId());
        lien.setEnjeuId(enjeuId);
        lien.setActionId(actionId);
        depot.saveAndFlush(lien);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, CHAMP, null, action.getNumero());
        return liste(enjeuId);
    }

    @Transactional
    public void retirer(UUID enjeuId, UUID actionId) {
        Enjeu enjeu = acces.exiger(enjeuId);
        acces.exigerDePouvoirPlanifier(enjeu);
        ActionContributive lien = depot.findByEnjeuIdAndActionId(enjeuId, actionId)
                .orElseThrow(() -> Saisie.introuvable("Cet enjeu ne cite pas cette action."));
        String numero = actions.findById(actionId).map(ActionEnjeu::getNumero).orElse(null);
        depot.delete(lien);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, CHAMP, numero, null);
    }

    /** Deux enjeux fusionnent : celui qui demeure cite ce que l'autre citait, hors ses propres actions. */
    void transferer(UUID de, UUID vers) {
        for (ActionContributive lien : depot.findAllByEnjeuIdOrderByCreatedAtAsc(de)) {
            boolean sienne = actions.findById(lien.getActionId()).filter(a -> vers.equals(a.getEnjeuId())).isPresent();
            if (sienne || depot.existsByEnjeuIdAndActionId(vers, lien.getActionId())) {
                depot.delete(lien);
            } else {
                lien.setEnjeuId(vers);
            }
        }
    }
}
