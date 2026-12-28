package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.CriterePertinence;
import com.qualiapproche.contexte.repository.CriterePertinenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Les critères posés à une direction qui n'a encore rien réglé ; ceux qu'elle a déjà restent tels quels. */
@Component
@RequiredArgsConstructor
public class CritereParDefaut {

    // code, libelle, aide, poids, determinant, ordre
    private static final List<Object[]> DEFAUTS = List.of(
            new Object[]{"C1", "Pouvoir d'influence",
                    "Capacité de la partie à imposer des exigences ou à modifier les décisions de l'organisation.",
                    25, false, 1},
            new Object[]{"C2", "Obligation légale ou réglementaire",
                    "Existence d'une obligation légale, réglementaire ou contractuelle imposant"
                            + " de tenir compte de cette partie. Note ≥ 3 → pertinente de droit.",
                    25, true,  2},
            new Object[]{"C3", "Impact sur la qualité",
                    "Degré auquel la satisfaction ou l'insatisfaction de cette partie influe sur la conformité des produits et services.",
                    20, false, 3},
            new Object[]{"C4", "Dépendance opérationnelle",
                    "Niveau de dépendance de l'organisation vis-à-vis de cette partie pour ses processus clés ou ses ressources.",
                    20, false, 4},
            new Object[]{"C5", "Niveau de risque associé",
                    "Probabilité et gravité d'un impact négatif si les attentes de cette partie ne sont pas prises en compte.",
                    10, false, 5}
    );

    private final CriterePertinenceRepository repo;

    public void initialiserPourDirection(UUID directionId) {
        for (Object[] d : DEFAUTS) {
            String code = (String) d[0];
            if (repo.findByCodeAndDirectionId(code, directionId).isEmpty()) {
                CriterePertinence c = CriterePertinence.builder()
                        .code(code)
                        .libelle((String) d[1])
                        .aide((String) d[2])
                        .poids((int) d[3])
                        .determinant((boolean) d[4])
                        .ordre((int) d[5])
                        .actif(true)
                        .build();
                repo.save(c);
            }
        }
    }
}
