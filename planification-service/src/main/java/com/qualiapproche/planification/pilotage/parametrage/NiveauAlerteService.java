package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametrageCodifie;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class NiveauAlerteService extends ParametrageCodifie<NiveauAlerte, NiveauAlerteDto> {

    private final ValeursLivrees valeursLivrees;

    public NiveauAlerteService(NiveauAlerteRepository depot, NiveauAlerteMapper mapper, ValeursLivrees valeursLivrees) {
        super(depot, mapper::toDto);
        this.valeursLivrees = valeursLivrees;
    }

    @Override
    protected String nom() {
        return "niveau d'alerte";
    }

    @Override
    protected NiveauAlerte nouveau() {
        NiveauAlerte entree = new NiveauAlerte();
        entree.setActif(true);
        return entree;
    }

    @Override
    protected void avantLecture(UUID directionId) {
        valeursLivrees.garantir(directionId);
    }

    @Override
    protected void recopierPropre(NiveauAlerteDto saisie, NiveauAlerte cible) {
        cible.setCouleur(Couleurs.exiger(saisie.getCouleur()));
        cible.setRang(saisie.getRang());
        cible.setNotifierCloche(saisie.isNotifierCloche());
        cible.setNotifierEmail(saisie.isNotifierEmail());
    }
}
