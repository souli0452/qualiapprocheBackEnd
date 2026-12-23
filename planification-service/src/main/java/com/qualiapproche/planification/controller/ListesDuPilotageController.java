package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.enumeration.FrequenceMesure;
import com.qualiapproche.planification.enumeration.OrigineDonnee;
import com.qualiapproche.planification.enumeration.SensPerformance;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

/**
 * Les listes fixes du formulaire indicateur : sens, fréquences, origines, pondérations. Ce sont
 * des énumérations — le calcul en dépend —, servies ici pour que l'écran n'en recopie pas les libellés.
 */
@RestController
@RequestMapping(UrlsPilotage.RACINE + "/listes")
@Tag(name = "Pilotage — objectifs et indicateurs")
@RequirePermissions(read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE})
public class ListesDuPilotageController {

    /** Un choix de liste : le code envoyé, le libellé affiché, et selon le cas un symbole ou un nombre de mois. */
    public record Choix(String code, String libelle, String symbole, Integer nbMois) {
    }

    public record Listes(List<Choix> sens, List<Choix> frequences, List<Choix> origines, List<Integer> ponderations) {
    }

    @Operation(summary = "Les listes fixes du formulaire indicateur")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Listes> listes() {
        return ResponseEntity.ok(new Listes(
                Arrays.stream(SensPerformance.values()).map(s -> new Choix(s.name(), s.libelle(), s.symbole(), null)).toList(),
                Arrays.stream(FrequenceMesure.values()).map(f -> new Choix(f.name(), f.libelle(), null, f.nbMois())).toList(),
                Arrays.stream(OrigineDonnee.values()).map(o -> new Choix(o.name(), o.libelle(), null, null)).toList(),
                List.of(1, 2, 3)));
    }
}
