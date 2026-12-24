package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.VueDto;
import com.qualiapproche.contexte.dto.VueSaisie;
import com.qualiapproche.contexte.service.VuesDuRegistreService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les vues personnelles du registre : lire les enjeux suffit pour en garder. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/vues")
@Tag(name = "Enjeux — vues enregistrées")
@RequirePermissions(create = {PermissionsEnjeux.LECTURE}, update = {PermissionsEnjeux.LECTURE}, read = {PermissionsEnjeux.LECTURE},
        delete = {PermissionsEnjeux.LECTURE})
public class VuesDuRegistreController {

    private final VuesDuRegistreService service;

    @Operation(summary = "Mes vues du registre")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<VueDto>> miennes() {
        return ResponseEntity.ok(service.miennes());
    }

    @Operation(summary = "Garder les filtres du registre sous un nom",
            description = "Trente vues par personne au plus ; deux ne portent pas le même nom.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<VueDto> creer(@RequestBody VueSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(saisie));
    }

    @Operation(summary = "Renommer une vue ou en changer les filtres")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{vueId}")
    public ResponseEntity<VueDto> modifier(@PathVariable("vueId") UUID vueId, @RequestBody VueSaisie saisie) {
        return ResponseEntity.ok(service.modifier(vueId, saisie));
    }

    @Operation(summary = "Supprimer une de mes vues")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/{vueId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> supprimer(@PathVariable("vueId") UUID vueId) {
        service.supprimer(vueId);
        return ResponseEntity.noContent().build();
    }
}
