package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import com.qualiapproche.contexte.pip.repository.CriterePertinenceRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class CritereParDefaut {

    // code, libelle, poids, determinant, ordre
    private static final List<Object[]> DEFAUTS = List.of(
            new Object[]{"C1", "Pouvoir d'influence",                25, false, 1},
            new Object[]{"C2", "Obligation légale ou réglementaire", 25, true,  2},
            new Object[]{"C3", "Impact sur la qualité",              20, false, 3},
            new Object[]{"C4", "Dépendance opérationnelle",          20, false, 4},
            new Object[]{"C5", "Niveau de risque associé",           10, false, 5}
    );

    private final CriterePertinenceRepository repo;

    public CritereParDefaut(CriterePertinenceRepository repo) {
        this.repo = repo;
    }

    public void initialiserPourDirection(UUID directionId) {
        for (Object[] d : DEFAUTS) {
            String code = (String) d[0];
            if (repo.findByCodeAndDirectionId(code, directionId).isEmpty()) {
                CriterePertinence c = CriterePertinence.builder()
                        .code(code)
                        .libelle((String) d[1])
                        .poids((int) d[2])
                        .determinant((boolean) d[3])
                        .ordre((int) d[4])
                        .actif(true)
                        .build();
                repo.save(c);
            }
        }
    }
}
