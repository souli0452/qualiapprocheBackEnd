package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.StrategieTraitement;
import com.qualiapproche.planification.repository.StrategieTraitementRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Les stratégies de traitement des risques (ISO 31000 §6.5.2). Le catalogue des quatre
 * stratégies est livré à la première lecture ; l'administrateur adapte libellés, correspondance
 * norme et bascule chaque stratégie.
 */
@Service
public class StrategieTraitementService extends ParametrageSimpleService<StrategieTraitement> {

    /** Le catalogue livré : code, libellé, correspondance ISO 31000 (6.5.2), plan d'action exigé. */
    static final List<Catalogue> LIVREES = List.of(
            new Catalogue("EVITER", "Éviter le risque", "Refus du risque / élimination de la source", true),
            new Catalogue("REDUIRE", "Réduire (probabilité et/ou gravité)",
                    "Modification de la vraisemblance ou des conséquences — levier précisé sur chaque action", true),
            new Catalogue("PARTAGER", "Partager ou transférer le risque",
                    "Partage du risque (contrat, assurance)", true),
            new Catalogue("ACCEPTER", "Accepter (décision éclairée)",
                    "Maintien du risque fondé sur une décision éclairée — justification obligatoire", false));

    record Catalogue(String code, String libelle, String correspondanceIso, boolean actionObligatoire) {
    }

    private final StrategieTraitementRepository depot;

    public StrategieTraitementService(StrategieTraitementRepository depot) {
        super(depot);
        this.depot = depot;
    }

    /** La liste de choix : le catalogue est livré à la première lecture de la direction. */
    @Override
    public List<StrategieTraitement> lister() {
        UUID directionId = com.qualiapproche.common.parametrage.DirectionCourante.exiger();
        List<StrategieTraitement> strategies = super.lister();
        if (strategies.isEmpty()) {
            int[] rang = {0};
            LIVREES.forEach(c -> {
                StrategieTraitement strategie = new StrategieTraitement();
                strategie.setCode(c.code());
                strategie.setLibelle(c.libelle());
                strategie.setCorrespondanceIso(c.correspondanceIso());
                strategie.setActionObligatoire(c.actionObligatoire());
                strategie.setActif(true);
                strategie.setOrdre(++rang[0]);
                strategie.setDirectionId(directionId);
                depot.save(strategie);
            });
            strategies = super.lister();
        }
        return strategies;
    }

    @Override
    protected String nom() {
        return "stratégie de traitement";
    }

    @Override
    protected StrategieTraitement nouveau() {
        return new StrategieTraitement();
    }

    @Override
    protected List<String> champsRecherche() {
        return List.of("libelle", "code");
    }

    @Override
    protected void recopier(StrategieTraitement saisie, StrategieTraitement cible) {
        cible.setCode(exigerTexte(saisie.getCode(), "code"));
        cible.setLibelle(exigerTexte(saisie.getLibelle(), "libellé"));
        cible.setCorrespondanceIso(saisie.getCorrespondanceIso());
        cible.setActionObligatoire(saisie.isActionObligatoire());
        cible.setActif(saisie.isActif());
        cible.setOrdre(saisie.getOrdre());
    }
}
