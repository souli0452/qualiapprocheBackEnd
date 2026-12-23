package com.qualiapproche.contexte.controller;

import com.qualiapproche.contexte.dto.EnjeuPublie;
import com.qualiapproche.contexte.dto.EnjeuxPublies;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Le registre validé, pour les autres services : le module Risques y rattache risques et opportunités. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux-publies")
@Tag(name = "Enjeux — entre services")
public class EnjeuxPubliesController {

    private final EnjeuRepository depot;

    @Operation(summary = "Le registre validé d'une direction", description = "Réservé aux services de la plateforme.")
    @PreAuthorize("@perm.appelDeService()")
    @Transactional(readOnly = true)
    @GetMapping
    public ResponseEntity<EnjeuxPublies> publies(@RequestParam("directionId") UUID directionId) {
        return ResponseEntity.ok(new EnjeuxPublies(depot
                .findAllByDirectionIdAndStatutInOrderByReference(directionId, StatutEnjeu.VALIDES).stream()
                .map(EnjeuPublie::de).toList()));
    }
}
