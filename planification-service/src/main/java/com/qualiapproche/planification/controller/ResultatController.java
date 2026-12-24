package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.ApercuDto;
import com.qualiapproche.planification.dto.DecisionSaisie;
import com.qualiapproche.planification.dto.PeriodeASaisirDto;
import com.qualiapproche.planification.dto.PieceDto;
import com.qualiapproche.planification.dto.RectificationSaisie;
import com.qualiapproche.planification.dto.ResultatDetailDto;
import com.qualiapproche.planification.dto.ResultatDto;
import com.qualiapproche.planification.dto.ResultatSaisie;
import com.qualiapproche.planification.entities.PieceJustificative;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.service.ResultatService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * La saisie et la validation des résultats (UC-12 à UC-15), page « Saisie des résultats ».
 *
 * <p>Lire : {@code pilotage-read} ou {@code pilotage-write}. Saisir, joindre une pièce, soumettre :
 * {@code pilotage-write}, puis le service vérifie que l'appelant est pilote, copilote ou responsable
 * de la mesure. Valider, rejeter : {@code pilotage-validate}, et le pilote du processus seul.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — résultats")
@RequirePermissions(
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.SAISIE},
        create = {PermissionsPilotage.SAISIE},
        update = {PermissionsPilotage.SAISIE},
        delete = {PermissionsPilotage.SAISIE},
        validate = {PermissionsPilotage.VALIDATION}
)
public class ResultatController {

    private final ResultatService service;

    @Operation(summary = "Onglet « À saisir » du processus", description = "Périodes échues sans résultat, en brouillon ou rejetées.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/a-saisir")
    public ResponseEntity<ApiResponse<List<PeriodeASaisirDto>>> aSaisir(@PathVariable("processusId") UUID processusId) {
        return ResponseEntity.ok(ApiResponse.success(service.aSaisir(processusId)));
    }

    @Operation(summary = "Mes saisies", description = "Les périodes à saisir des indicateurs dont je suis responsable de la mesure.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/mes-saisies")
    public ResponseEntity<ApiResponse<List<PeriodeASaisirDto>>> mesSaisies() {
        return ResponseEntity.ok(ApiResponse.success(service.mesSaisies()));
    }

    @Operation(summary = "Mes confirmations", description = "Les résultats validés par le pilote qui attendent ma confirmation, "
            + "comme autorité de validation de leur indicateur.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/mes-confirmations")
    public ResponseEntity<ApiResponse<List<ResultatDto>>> mesConfirmations() {
        return ResponseEntity.ok(ApiResponse.success(service.mesConfirmations()));
    }

    @Operation(summary = "Résultats du processus", description = "Filtrés par statut : SOUMIS pour l'onglet « À valider ».")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/resultats")
    public ResponseEntity<ApiResponse<List<ResultatDto>>> duProcessus(
            @PathVariable("processusId") UUID processusId,
            @RequestParam(value = "statut", required = false) List<StatutResultat> statuts) {
        return ResponseEntity.ok(ApiResponse.success(service.duProcessus(processusId, statuts)));
    }

    @Operation(summary = "Résultats d'un indicateur", description = "Par période, de la plus ancienne à la plus récente.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/indicateurs/{indicateurId}/resultats")
    public ResponseEntity<ApiResponse<List<ResultatDto>>> deLIndicateur(@PathVariable("indicateurId") UUID indicateurId) {
        return ResponseEntity.ok(ApiResponse.success(service.deLIndicateur(indicateurId)));
    }

    @Operation(summary = "Le résultat d'une période", description = "Valeur, statut, pièces et historique de saisie et de validation.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/resultats/{id}")
    public ResponseEntity<ResultatDetailDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "Aperçu d'une valeur", description = "Écart, taux d'atteinte et statut, sans rien enregistrer.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/periodes/{periodeId}/apercu")
    public ResponseEntity<ApercuDto> apercu(@PathVariable("periodeId") UUID periodeId,
                                            @RequestParam("valeur") BigDecimal valeur) {
        return ResponseEntity.ok(service.apercu(periodeId, valeur));
    }

    @Operation(summary = "Saisir le résultat d'une période",
            description = "Enregistre en brouillon ; reprend un brouillon ou corrige un résultat rejeté.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/periodes/{periodeId}/resultat")
    public ResponseEntity<ResultatDto> saisir(@PathVariable("periodeId") UUID periodeId, @RequestBody ResultatSaisie saisie) {
        return ResponseEntity.ok(service.saisir(periodeId, saisie));
    }

    @Operation(summary = "Soumettre pour validation", description = "Ouvre le circuit de validation chez le pilote du processus.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/resultats/{id}/soumettre")
    public ResponseEntity<ResultatDto> soumettre(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.soumettre(id));
    }

    @Operation(summary = "Enregistrer et valider",
            description = "Le pilote saisit et valide d'un geste, sans circuit ; le résultat porte la trace « auto-validé ». "
                    + "La preuve reste obligatoire : à joindre au brouillon avant ce geste.")
    @PreAuthorize("@perm.canUpdate(this) and @perm.canValidate(this)")
    @PostMapping("/periodes/{periodeId}/resultat/valider")
    public ResponseEntity<ResultatDto> enregistrerEtValider(@PathVariable("periodeId") UUID periodeId,
                                                            @RequestBody ResultatSaisie saisie) {
        return ResponseEntity.ok(service.enregistrerEtValider(periodeId, saisie));
    }

    @Operation(summary = "Demander la rectification d'un résultat validé",
            description = "Crée, ou reprend, la nouvelle version en brouillon : y joindre la nouvelle preuve, puis la soumettre. "
                    + "L'ancienne valeur compte jusqu'à la décision ; demandée par le pilote, la décision revient au responsable qualité.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/resultats/{id}/rectification")
    public ResponseEntity<ResultatDto> demanderRectification(@PathVariable("id") UUID id,
                                                             @RequestBody RectificationSaisie saisie) {
        return ResponseEntity.ok(service.demanderRectification(id, saisie));
    }

    @Operation(summary = "Valider le résultat", description = "Réservé au pilote du processus.")
    @PreAuthorize("@perm.canValidate(this)")
    @PostMapping("/resultats/{id}/valider")
    public ResponseEntity<ResultatDto> valider(@PathVariable("id") UUID id,
                                               @RequestBody(required = false) DecisionSaisie decision) {
        return ResponseEntity.ok(service.valider(id, decision));
    }

    @Operation(summary = "Confirmer le résultat",
            description = "Double validation : l'autorité de validation du processus confirme la validation du pilote ; le résultat compte.")
    @PreAuthorize("@perm.canValidate(this)")
    @PostMapping("/resultats/{id}/confirmer")
    public ResponseEntity<ResultatDto> confirmer(@PathVariable("id") UUID id,
                                                 @RequestBody(required = false) DecisionSaisie decision) {
        return ResponseEntity.ok(service.confirmer(id, decision));
    }

    @Operation(summary = "Renvoyer le résultat au pilote",
            description = "Double validation : l'autorité ne confirme pas ; le motif est obligatoire. Le résultat revient au pilote,"
                    + " dans un nouveau circuit.")
    @PreAuthorize("@perm.canValidate(this)")
    @PostMapping("/resultats/{id}/renvoyer")
    public ResponseEntity<ResultatDto> renvoyerAuPilote(@PathVariable("id") UUID id, @RequestBody DecisionSaisie decision) {
        return ResponseEntity.ok(service.renvoyerAuPilote(id, decision));
    }

    @Operation(summary = "Rejeter le résultat", description = "Réservé au pilote du processus ; le motif est obligatoire.")
    @PreAuthorize("@perm.canValidate(this)")
    @PostMapping("/resultats/{id}/rejeter")
    public ResponseEntity<ResultatDto> rejeter(@PathVariable("id") UUID id, @RequestBody DecisionSaisie decision) {
        return ResponseEntity.ok(service.rejeter(id, decision));
    }

    @Operation(summary = "Joindre une pièce justificative", description = "25 Mo au plus ; tant que le résultat n'est pas soumis.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping(value = "/resultats/{id}/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PieceDto> deposer(@PathVariable("id") UUID id, @RequestPart("fichier") MultipartFile fichier) {
        return ResponseEntity.ok(service.deposer(id, fichier));
    }

    @Operation(summary = "Télécharger une pièce justificative")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/resultats/{id}/pieces/{pieceId}")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable("id") UUID id, @PathVariable("pieceId") UUID pieceId) {
        PieceJustificative piece = service.piece(id, pieceId);
        MediaType type = piece.getType() == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(piece.getType());
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(piece.getNom(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(service.contenu(piece)));
    }

    @Operation(summary = "Retirer une pièce justificative", description = "Tant que le résultat n'est pas soumis.")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/resultats/{id}/pieces/{pieceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> retirer(@PathVariable("id") UUID id, @PathVariable("pieceId") UUID pieceId) {
        service.retirerPiece(id, pieceId);
        return ResponseEntity.noContent().build();
    }
}
