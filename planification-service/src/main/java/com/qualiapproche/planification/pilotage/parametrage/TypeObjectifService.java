package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametrageCodifie;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TypeObjectifService extends ParametrageCodifie<TypeObjectif, TypeObjectifDto> {

    private final ValeursLivrees valeursLivrees;

    public TypeObjectifService(TypeObjectifRepository depot, TypeObjectifMapper mapper, ValeursLivrees valeursLivrees) {
        super(depot, mapper::toDto);
        this.valeursLivrees = valeursLivrees;
    }

    @Override
    protected String nom() {
        return "type d'objectif";
    }

    @Override
    protected TypeObjectif nouveau() {
        TypeObjectif entree = new TypeObjectif();
        entree.setActif(true);
        return entree;
    }

    @Override
    protected void avantLecture(UUID directionId) {
        valeursLivrees.garantir(directionId);
    }

    @Override
    protected void recopierPropre(TypeObjectifDto saisie, TypeObjectif cible) {
        // Aucun champ propre : code, libellé et rang suffisent.
    }
}
