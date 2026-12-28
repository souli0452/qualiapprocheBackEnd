package com.qualiapproche.evaluation.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.evaluation.dto.DemandeDeModificationDto;
import com.qualiapproche.evaluation.service.DemandeDeModificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Une demande de modification, lue par son seul identifiant : c'est tout ce que le lien du courriel connaît. */
@RestController
@RequiredArgsConstructor
@RequestMapping(AuditUrls.DEMANDES_DE_MODIFICATION)
@RequirePermissions(read = {"audit-read", "audit-write", "audit-conduct", "audit-validate"})
public class DemandeDeModificationController {

    private final DemandeDeModificationService service;

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/get/{id}")
    public ResponseEntity<DemandeDeModificationDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }
}
