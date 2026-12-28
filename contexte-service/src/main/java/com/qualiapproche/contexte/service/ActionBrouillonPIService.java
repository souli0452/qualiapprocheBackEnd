package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.dto.ActionBrouillonDto;
import com.qualiapproche.contexte.dto.ActionBrouillonSaisie;
import com.qualiapproche.contexte.entities.ActionBrouillonPI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.StatutActionPI;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.ActionBrouillonPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Les actions proposées pour une partie intéressée, jusqu'à leur rattachement à une action réelle. */
@Service
@RequiredArgsConstructor
public class ActionBrouillonPIService {

    private final ActionBrouillonPIRepository repo;
    private final Numerotation numerotation;
    private final AccesAuxPartiesInteressees acces;
    private final ExigencePIService exigences;
    private final Organisme organisme;
    private final Journal journal;

    @Transactional(readOnly = true)
    public Page<ActionBrouillonDto> listerParPI(UUID partieInteresseeId, Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        acces.exiger(partieInteresseeId);
        return repo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, dir, pageable)
                .map(ActionBrouillonDto::de);
    }

    @Transactional(readOnly = true)
    public ActionBrouillonDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return ActionBrouillonDto.de(trouver(id, dir));
    }

    @Transactional
    public ActionBrouillonDto creer(ActionBrouillonSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = acces.exiger(saisie.partieInteresseeId());
        if (saisie.exigenceId() != null) {
            exigences.exigerDe(saisie.exigenceId(), pi.getId());
        }
        ActionBrouillonPI action = ActionBrouillonPI.builder()
                .reference(numerotation.actionProposee(dir))
                .partieInteresseeId(saisie.partieInteresseeId())
                .exigenceId(saisie.exigenceId())
                .typeAction(saisie.typeAction())
                .libelle(saisie.libelle())
                .description(saisie.description())
                .responsableId(organisme.personneRetenue(saisie.responsableId(), null))
                .dateEcheance(saisie.dateEcheance())
                .priorite(saisie.priorite())
                .statut(StatutActionPI.BROUILLON)
                .observations(saisie.observations())
                .build();
        ActionBrouillonPI creee = repo.save(action);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.CREATION, "action", null,
                creee.getReference() + " — " + creee.getLibelle());
        return ActionBrouillonDto.de(creee);
    }

    @Transactional
    public ActionBrouillonDto formaliser(UUID id, UUID actionExterneId) {
        UUID dir = DirectionCourante.exiger();
        ActionBrouillonPI action = trouver(id, dir);
        if (!action.peutEtreModifiee()) {
            throw new BusinessException("L'action ne peut plus être modifiée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        StatutActionPI avant = action.getStatut();
        action.formaliser(actionExterneId);
        ActionBrouillonPI formalisee = repo.save(action);
        journal.action(acces.objetDe(formalisee.getPartieInteresseeId()), ActionJournal.MODIFICATION, "action",
                avant.libelle(), formalisee.getReference() + " — " + formalisee.getStatut().libelle());
        return ActionBrouillonDto.de(formalisee);
    }

    private ActionBrouillonPI trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(a -> directionId.equals(a.getDirectionId())).filter(a -> acces.voit(a.getPartieInteresseeId()))
                .orElseThrow(() -> new BusinessException("Action introuvable", HttpStatus.NOT_FOUND));
    }
}
