package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.ActionContributiveSaisie;
import com.qualiapproche.contexte.dto.ActionEnjeuDto;
import com.qualiapproche.contexte.service.ActionsContributivesService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les actions qu'un enjeu cite chez un autre, en lecture seule. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/{id}/actions-contributives")
@Tag(name = "Enjeux — actions")
@RequirePermissions(
        create = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        read = {PermissionsEnjeux.LECTURE},
        delete = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION}
)
public class ActionsContributivesController {

    private final ActionsContributivesService service;

    @Operation(summary = "Les actions d'autres enjeux que celui-ci cite",
            description = "En lecture seule ; elles se suivent chez leur enjeu d'origine.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<ActionEnjeuDto>> liste(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.liste(id));
    }

    @Operation(summary = "Citer l'action d'un autre enjeu", description = "Elle se suit chez son enjeu d'origine, et n'avance que lui.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<List<ActionEnjeuDto>> citer(@PathVariable("id") UUID id, @RequestBody ActionContributiveSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.citer(id, saisie.actionId()));
    }

    @Operation(summary = "Ne plus citer une action", description = "L'action elle-même n'est pas touchée.")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/{actionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> retirer(@PathVariable("id") UUID id, @PathVariable("actionId") UUID actionId) {
        service.retirer(id, actionId);
        return ResponseEntity.noContent().build();
    }
}
