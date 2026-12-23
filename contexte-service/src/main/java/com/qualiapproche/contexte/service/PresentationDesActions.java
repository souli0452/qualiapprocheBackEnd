package com.qualiapproche.contexte.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.dto.ActionEnjeuDto;
import com.qualiapproche.contexte.dto.PreuveDto;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Preuve;
import com.qualiapproche.contexte.repository.PreuveRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Les actions telles que l'écran les montre, sans révéler l'enjeu confidentiel dont elles relèvent. */
@Component
@RequiredArgsConstructor
public class PresentationDesActions {

    private final PreuveRepository preuves;
    private final AccesAuxEnjeux acces;

    ActionEnjeuDto une(ActionEnjeu action, Enjeu enjeu) {
        return toutes(List.of(action), Map.of(enjeu.getId(), enjeu)).get(0);
    }

    List<ActionEnjeuDto> toutes(List<ActionEnjeu> actions, Map<UUID, Enjeu> enjeux) {
        if (actions.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<PreuveDto>> jointes = preuves.findAllByRessourceIdIn(actions.stream().map(ActionEnjeu::getId).toList())
                .stream().collect(Collectors.groupingBy(Preuve::getRessourceId, Collectors.mapping(PreuveDto::de, Collectors.toList())));
        LocalDate jour = LocalDate.now();
        return actions.stream().map(a -> versDto(a, enjeux.get(a.getEnjeuId()), jointes.getOrDefault(a.getId(), List.of()), jour))
                .toList();
    }

    private ActionEnjeuDto versDto(ActionEnjeu a, Enjeu enjeu, List<PreuveDto> jointes, LocalDate jour) {
        return new ActionEnjeuDto(a.getId(), a.getNumero(), enjeu.getId(), enjeu.getReference(),
                acces.visible(enjeu) ? enjeu.getIntitule() : null, a.getBoucle(), a.getIntitule(), a.getDescription(),
                a.getTypeAction(), a.getProcessusId(), a.getProcessusLibelle(), a.getPriorite(), a.getResponsableId(),
                a.getResponsableNom(), a.getContributeurs(), a.getDesigneParNom(), a.getDateDebutPrevue(), a.getDateEcheance(),
                a.getDateRealisation(), a.getNbReports(), a.getAvancement(), a.getRessourcesHumaines(),
                a.getRessourcesMaterielles(), a.getRessourcesExternes(), a.getBudgetEstime(), a.getBudgetConsomme(),
                a.getCritereEfficacite(), a.getValeurCible(), a.getMethodeVerification(), a.getDateVerificationPrevue(),
                a.getConstatEfficacite(), a.getMoyensSurveillance(), a.getFrequenceSuivi(), a.getStatut(), a.getStatut().libelle(),
                a.enRetard(jour), a.getMotifAnnulation(),
                a.getStatut() == StatutAction.BROUILLON ? ControleDuPlan.manquants(a) : List.of(), jointes);
    }
}
