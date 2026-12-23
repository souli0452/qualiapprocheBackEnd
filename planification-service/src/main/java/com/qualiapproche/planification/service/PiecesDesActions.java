package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.PieceDto;
import com.qualiapproche.planification.entities.PieceDAction;
import com.qualiapproche.planification.repository.PieceDActionRepository;
import com.qualiapproche.storage.AbstractFichierService;
import com.qualiapproche.storage.StorageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Les fichiers joints aux actions du registre, sur le serveur d'objets. */
@Service
public class PiecesDesActions extends AbstractFichierService<PieceDAction> {

    private final PieceDActionRepository depot;

    public PiecesDesActions(StorageService storageService, PieceDActionRepository depot) {
        super(storageService);
        this.depot = depot;
    }

    @Override
    protected String dossierDuModule() {
        return "risques";
    }

    @Override
    protected PieceDAction creerPiece(UUID actionId) {
        PieceDAction piece = new PieceDAction();
        piece.setActionId(actionId);
        piece.setDirectionId(DirectionCourante.exiger());
        return piece;
    }

    @Override
    protected PieceDAction enregistrer(PieceDAction piece) {
        return depot.save(piece);
    }

    @Override
    protected List<PieceDAction> piecesDe(UUID actionId) {
        return depot.findAllByActionIdOrderByCreatedAtAsc(actionId);
    }

    @Override
    protected void oublier(List<PieceDAction> pieces) {
        depot.deleteAll(pieces);
    }

    public List<PieceDAction> de(UUID actionId) {
        return piecesDe(actionId);
    }

    Map<UUID, List<PieceDto>> parAction(Collection<UUID> actionIds) {
        return actionIds.isEmpty() ? Map.of() : depot.findAllByActionIdIn(actionIds).stream()
                .collect(Collectors.groupingBy(PieceDAction::getActionId, Collectors.mapping(PieceDto::de, Collectors.toList())));
    }

    /** La pièce, si elle est bien jointe à cette action. */
    public PieceDAction exiger(UUID actionId, UUID pieceId) {
        return depot.findById(pieceId).filter(p -> actionId.equals(p.getActionId()))
                .orElseThrow(() -> new BusinessException("Aucune pièce ne porte cet identifiant : " + pieceId, HttpStatus.NOT_FOUND));
    }
}
