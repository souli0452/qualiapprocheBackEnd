package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.PieceJustificative;
import com.qualiapproche.planification.repository.PieceJustificativeRepository;
import com.qualiapproche.storage.AbstractFichierService;
import com.qualiapproche.storage.StorageService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Les pièces justificatives des résultats, sur le serveur d'objets : le rangement, les bornes
 * (25 Mo, types admis) et la lecture viennent de {@link AbstractFichierService}.
 */
@Service
public class PiecesJustificatives extends AbstractFichierService<PieceJustificative> {

    private final PieceJustificativeRepository depot;

    public PiecesJustificatives(StorageService storageService, PieceJustificativeRepository depot) {
        super(storageService);
        this.depot = depot;
    }

    @Override
    protected String dossierDuModule() {
        return "pilotage";
    }

    @Override
    protected PieceJustificative creerPiece(UUID dossierId) {
        PieceJustificative piece = new PieceJustificative();
        piece.setResultatMesureId(dossierId);
        return piece;
    }

    @Override
    protected PieceJustificative enregistrer(PieceJustificative piece) {
        return depot.save(piece);
    }

    @Override
    protected List<PieceJustificative> piecesDe(UUID dossierId) {
        return depot.findAllByResultatMesureIdOrderByCreatedAtAsc(dossierId);
    }

    @Override
    protected void oublier(List<PieceJustificative> pieces) {
        depot.deleteAll(pieces);
    }

    public List<PieceJustificative> de(UUID resultatId) {
        return piecesDe(resultatId);
    }
}
