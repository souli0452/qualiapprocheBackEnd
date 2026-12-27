package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.ActionBrouillonDto;
import com.qualiapproche.contexte.pip.dto.ActionBrouillonSaisie;
import com.qualiapproche.contexte.pip.entities.ActionBrouillonPI;
import com.qualiapproche.contexte.pip.enumeration.StatutActionPI;
import com.qualiapproche.contexte.pip.repository.ActionBrouillonPIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ActionBrouillonPIService {

    private final ActionBrouillonPIRepository repo;
    private final NumerotationPI numerotation;
    private final PartieInteresseeRepository piRepo;

    public ActionBrouillonPIService(ActionBrouillonPIRepository repo, NumerotationPI numerotation,
                                    PartieInteresseeRepository piRepo) {
        this.repo = repo;
        this.numerotation = numerotation;
        this.piRepo = piRepo;
    }

    @Transactional(readOnly = true)
    public Page<ActionBrouillonDto> listerParPI(UUID partieInteresseeId, Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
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
        // L11 — vérifier que la PI appartient bien à la direction courante
        piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        ActionBrouillonPI action = ActionBrouillonPI.builder()
                .reference(numerotation.prochainAction(dir))
                .partieInteresseeId(saisie.partieInteresseeId())
                .exigenceId(saisie.exigenceId())
                .typeAction(saisie.typeAction())
                .libelle(saisie.libelle())
                .description(saisie.description())
                .responsableId(saisie.responsableId())
                .dateEcheance(saisie.dateEcheance())
                .priorite(saisie.priorite())
                .statut(StatutActionPI.BROUILLON)
                .observations(saisie.observations())
                .build();
        return ActionBrouillonDto.de(repo.save(action));
    }

    @Transactional
    public ActionBrouillonDto formaliser(UUID id, UUID actionExterneId) {
        UUID dir = DirectionCourante.exiger();
        ActionBrouillonPI action = trouver(id, dir);
        if (!action.peutEtreModifiee()) {
            throw new BusinessException("L'action ne peut plus être modifiée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        action.formaliser(actionExterneId);
        return ActionBrouillonDto.de(repo.save(action));
    }

    private ActionBrouillonPI trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(a -> directionId.equals(a.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Action introuvable", HttpStatus.NOT_FOUND));
    }
}
