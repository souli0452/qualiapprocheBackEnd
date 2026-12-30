package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.CotationOpportuniteDto;
import com.qualiapproche.planification.dto.CotationOpportuniteSaisie;
import com.qualiapproche.planification.dto.JournalDto;
import com.qualiapproche.planification.dto.ListesOpportunitesDto;
import com.qualiapproche.planification.dto.MesureBeneficeDto;
import com.qualiapproche.planification.dto.MesureBeneficeSaisie;
import com.qualiapproche.planification.dto.OpportuniteDto;
import com.qualiapproche.planification.dto.OpportuniteResumeDto;
import com.qualiapproche.planification.dto.OpportuniteSaisie;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.service.OpportuniteService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** L'API du registre des opportunités, de leurs cotations et de leurs mesures de bénéfice. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/opportunites")
@Tag(name = "Opportunités — registre")
@RequirePermissions(
        create = {PermissionsRisques.SOUMISSION, PermissionsRisques.COTATION,
                PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        update = {PermissionsRisques.SOUMISSION, PermissionsRisques.COTATION,
                PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class OpportuniteController {

    private final OpportuniteService service;

    @Operation(summary = "Le registre des opportunités (paginé)",
            description = "Filtrable par processus et statut ; paginé en base : page (défaut 0), "
                    + "size (défaut 10), sort (défaut reference,desc).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<OpportuniteResumeDto>> registre(
            @RequestParam(value = "processusId", required = false) UUID processusId,
            @RequestParam(value = "statut", required = false) StatutOpportunite statut,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.registre(processusId, statut, pageable));
    }

    @Operation(summary = "Les listes du formulaire")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/listes")
    public ResponseEntity<ListesOpportunitesDto> listes() {
        return ResponseEntity.ok(ListesOpportunitesDto.toutes());
    }

    @Operation(summary = "La fiche opportunité")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}")
    public ResponseEntity<OpportuniteDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "L'historique de la fiche et de ses décisions")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/historique")
    public ResponseEntity<List<JournalDto>> historique(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.historique(id));
    }

    @Operation(summary = "Déclarer une opportunité", description = "Création au brouillon et ouverture du circuit OPPORTUNITE.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<OpportuniteDto> creer(@RequestBody OpportuniteSaisie saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @Operation(summary = "Compléter la fiche et son indicateur")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<OpportuniteDto> modifier(@PathVariable("id") UUID id,
                                                   @RequestBody OpportuniteSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "L'historique des cotations")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/cotations")
    public ResponseEntity<List<CotationOpportuniteDto>> cotations(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.cotations(id));
    }

    @Operation(summary = "Coter Attractivité × Faisabilité", description = "Axes de 1 à 5 ; la cotation est historisée.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/cotations")
    public ResponseEntity<OpportuniteDto> coter(@PathVariable("id") UUID id,
                                                @RequestBody CotationOpportuniteSaisie saisie) {
        return ResponseEntity.ok(service.coter(id, saisie));
    }

    @Operation(summary = "L'historique des mesures de bénéfice")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/mesures")
    public ResponseEntity<List<MesureBeneficeDto>> mesures(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.mesures(id));
    }

    @Operation(summary = "Mesurer un bénéfice", description = "La jauge est calculée, bornée de 0 à 100 et historisée.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/mesures")
    public ResponseEntity<OpportuniteDto> mesurer(@PathVariable("id") UUID id,
                                                  @RequestBody MesureBeneficeSaisie saisie) {
        return ResponseEntity.ok(service.mesurer(id, saisie));
    }
}
