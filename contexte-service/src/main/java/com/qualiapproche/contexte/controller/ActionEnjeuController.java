package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.dto.ActionEnjeuDto;
import com.qualiapproche.contexte.dto.ActionSaisie;
import com.qualiapproche.contexte.dto.AnnulationSaisie;
import com.qualiapproche.contexte.dto.DesignationSaisie;
import com.qualiapproche.contexte.dto.FiltreActions;
import com.qualiapproche.contexte.dto.PreuveDto;
import com.qualiapproche.contexte.dto.RattachementSaisie;
import com.qualiapproche.contexte.dto.ReportSaisie;
import com.qualiapproche.contexte.dto.SuiviActionSaisie;
import com.qualiapproche.contexte.service.ActionEnjeuService;
import com.qualiapproche.contexte.service.Preuves;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * Les actions des plans de traitement. Leur responsable les suit avec le seul droit de lecture : le
 * service vérifie que l'action est bien la sienne.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux")
@Tag(name = "Enjeux — actions")
@RequirePermissions(
        create = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        update = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        read = {PermissionsEnjeux.LECTURE},
        delete = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION}
)
public class ActionEnjeuController {

    private final ActionEnjeuService service;
    private final Preuves preuves;

    @Operation(summary = "Toutes les actions des enjeux, filtrées et paginées")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/actions")
    public ResponseEntity<Page<ActionEnjeuDto>> registre(
            @RequestParam(value = "texte", required = false) String texte,
            @RequestParam(value = "statut", required = false) List<StatutAction> statuts,
            @RequestParam(value = "enjeuId", required = false) UUID enjeuId,
            @RequestParam(value = "processusId", required = false) UUID processusId,
            @RequestParam(value = "responsableId", required = false) UUID responsableId,
            @RequestParam(value = "enRetard", required = false) Boolean enRetard,
            @PageableDefault(size = 20) Pageable page) {
        return ResponseEntity.ok(service.registre(new FiltreActions(texte, statuts, enjeuId, processusId, responsableId, enRetard), page));
    }

    @Operation(summary = "Lire une action",
            description = "Son responsable la lit même s'il ne voit pas l'enjeu confidentiel dont elle relève.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/actions/{actionId}")
    public ResponseEntity<ActionEnjeuDto> lire(@PathVariable("actionId") UUID actionId) {
        return ResponseEntity.ok(service.lire(actionId));
    }

    @Operation(summary = "Reprendre une action comme modèle",
            description = "Rend la saisie préremplie, sans dates ni responsable ; rien n'est créé tant qu'elle n'est pas ajoutée à un plan.")
    @PreAuthorize("@perm.canCreate(this)")
    @GetMapping("/actions/{actionId}/modele")
    public ResponseEntity<ActionSaisie> modele(@PathVariable("actionId") UUID actionId) {
        return ResponseEntity.ok(service.modele(actionId));
    }

    @Operation(summary = "Ajouter une action au plan", description = "Un brouillon avant la validation ; engagée aussitôt pendant le traitement.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/actions")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<ActionEnjeuDto> ajouter(@PathVariable("id") UUID id, @RequestBody ActionSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.ajouter(id, saisie));
    }

    @Operation(summary = "Modifier une action au brouillon", description = "La fiche entière est attendue.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/actions/{actionId}")
    public ResponseEntity<ActionEnjeuDto> modifier(@PathVariable("actionId") UUID actionId, @RequestBody ActionSaisie saisie) {
        return ResponseEntity.ok(service.modifier(actionId, saisie));
    }

    @Operation(summary = "Supprimer une action au brouillon")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/actions/{actionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> supprimer(@PathVariable("actionId") UUID actionId) {
        service.supprimer(actionId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Annuler une action engagée",
            description = "Avec la gestion des enjeux ; sinon l'annulation est demandée au responsable qualité.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/actions/{actionId}/annulation")
    public ResponseEntity<ActionEnjeuDto> annuler(@PathVariable("actionId") UUID actionId, @RequestBody AnnulationSaisie saisie) {
        return ResponseEntity.ok(service.annuler(actionId, saisie.motif()));
    }

    @Operation(summary = "Rattacher une action à un autre enjeu en traitement",
            description = "Elle y repart sous un nouveau numéro ; ici, elle est annulée avec ce renvoi. Demande la gestion des enjeux.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/actions/{actionId}/rattachement")
    public ResponseEntity<ActionEnjeuDto> rattacher(@PathVariable("actionId") UUID actionId, @RequestBody RattachementSaisie saisie) {
        return ResponseEntity.ok(service.rattacher(actionId, saisie.enjeuId()));
    }

    @Operation(summary = "Confier l'action à un autre responsable", description = "Tant qu'elle reste à réaliser.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/actions/{actionId}/responsable")
    public ResponseEntity<ActionEnjeuDto> confier(@PathVariable("actionId") UUID actionId, @RequestBody DesignationSaisie saisie) {
        return ResponseEntity.ok(service.confier(actionId, saisie.responsableId()));
    }

    @Operation(summary = "Reporter l'échéance", description = "Deux fois au plus, avec un motif.")
    @PreAuthorize("@perm.canRead(this)")
    @PostMapping("/actions/{actionId}/report")
    public ResponseEntity<ActionEnjeuDto> reporter(@PathVariable("actionId") UUID actionId, @RequestBody ReportSaisie saisie) {
        return ResponseEntity.ok(service.reporter(actionId, saisie));
    }

    @Operation(summary = "Mettre à jour l'avancement et le budget consommé")
    @PreAuthorize("@perm.canRead(this)")
    @PutMapping("/actions/{actionId}/suivi")
    public ResponseEntity<ActionEnjeuDto> suivre(@PathVariable("actionId") UUID actionId, @RequestBody SuiviActionSaisie saisie) {
        return ResponseEntity.ok(service.suivre(actionId, saisie));
    }

    @Operation(summary = "Joindre une preuve de réalisation",
            description = "PDF, DOCX, XLSX, PPTX, PNG ou JPG, 20 Mo au plus ; exigée pour déclarer l'action réalisée.")
    @PreAuthorize("@perm.canRead(this)")
    @PostMapping(value = "/actions/{actionId}/preuves", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<PreuveDto> joindre(@PathVariable("actionId") UUID actionId, @RequestPart("fichier") MultipartFile fichier) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.joindre(actionId, fichier));
    }

    @Operation(summary = "Télécharger une preuve")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/actions/{actionId}/preuves/{preuveId}")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable("actionId") UUID actionId,
                                                           @PathVariable("preuveId") UUID preuveId) {
        return Telechargement.de(service.preuve(actionId, preuveId), preuves);
    }

    @Operation(summary = "Retirer une preuve", description = "Tant que l'action reste à réaliser.")
    @PreAuthorize("@perm.canRead(this)")
    @DeleteMapping("/actions/{actionId}/preuves/{preuveId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> retirer(@PathVariable("actionId") UUID actionId, @PathVariable("preuveId") UUID preuveId) {
        service.retirer(actionId, preuveId);
        return ResponseEntity.noContent().build();
    }
}
