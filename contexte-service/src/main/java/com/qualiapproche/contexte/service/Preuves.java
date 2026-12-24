package com.qualiapproche.contexte.service;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.entities.Preuve;
import com.qualiapproche.contexte.repository.PreuveRepository;
import com.qualiapproche.contexte.utils.Saisie;
import com.qualiapproche.storage.AbstractFichierService;
import com.qualiapproche.storage.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Les preuves des actions et des évaluations, sur le serveur d'objets. */
@Service
public class Preuves extends AbstractFichierService<Preuve> {

    private final PreuveRepository depot;

    public Preuves(StorageService storageService, PreuveRepository depot) {
        super(storageService);
        this.depot = depot;
    }

    @Override
    public Preuve deposer(MultipartFile fichier, UUID ressourceId, String sousDossier) {
        PieceAdmise.verifier(fichier);
        return super.deposer(fichier, ressourceId, sousDossier);
    }

    @Override
    protected String dossierDuModule() {
        return "enjeux";
    }

    @Override
    protected Preuve creerPiece(UUID ressourceId) {
        Preuve preuve = new Preuve();
        preuve.setRessourceId(ressourceId);
        preuve.setDirectionId(DirectionCourante.exiger());
        return preuve;
    }

    @Override
    protected Preuve enregistrer(Preuve preuve) {
        return depot.save(preuve);
    }

    @Override
    protected List<Preuve> piecesDe(UUID ressourceId) {
        return depot.findAllByRessourceIdOrderByCreatedAtAsc(ressourceId);
    }

    @Override
    protected void oublier(List<Preuve> preuves) {
        depot.deleteAll(preuves);
    }

    public List<Preuve> de(UUID ressourceId) {
        return piecesDe(ressourceId);
    }

    /** La preuve, si elle appuie bien cette action ou cette évaluation. */
    public Preuve exiger(UUID ressourceId, UUID preuveId) {
        return depot.findById(preuveId).filter(p -> ressourceId.equals(p.getRessourceId()))
                .orElseThrow(() -> Saisie.introuvable("Aucune preuve ne porte cet identifiant : " + preuveId));
    }
}
