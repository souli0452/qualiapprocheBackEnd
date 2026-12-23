package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.JournalDto;
import com.qualiapproche.planification.entities.JournalPilotage;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import com.qualiapproche.planification.service.ProcessusService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** L'historique des modifications d'un processus (UC-08), en lecture seule et du plus récent au plus ancien. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — historique")
@RequirePermissions(read = {PermissionsPilotage.LECTURE})
public class JournalController {

    private final JournalPilotageRepository depot;
    private final ProcessusService processus;

    @Operation(summary = "Le journal du processus", description = "Filtrable par type d'objet : Objectif, Indicateur…")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/journal")
    @Transactional(readOnly = true)
    public ResponseEntity<Page<JournalDto>> journal(@PathVariable("processusId") UUID processusId,
                                                    @RequestParam(value = "type", required = false) String type,
                                                    @ParameterObject Pageable pageable) {
        processus.exigerAcces(processusId);
        UUID directionId = DirectionCourante.exiger();
        Page<JournalPilotage> lignes = type == null || type.isBlank()
                ? depot.findAllByDirectionIdAndStructureIdOrderByCreatedAtDesc(directionId, processusId, pageable)
                : depot.findAllByDirectionIdAndStructureIdAndEntiteTypeOrderByCreatedAtDesc(directionId, processusId, type, pageable);
        return ResponseEntity.ok(lignes.map(JournalDto::de));
    }
}
