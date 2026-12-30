package com.qualiapproche.evaluation.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.evaluation.dto.DemandeDeModificationDto;
import com.qualiapproche.evaluation.dto.EtapeDuCircuitDto;
import com.qualiapproche.evaluation.dto.ProgrammeAuditDto;
import com.qualiapproche.evaluation.service.CircuitsDeLAudit;
import com.qualiapproche.evaluation.service.DemandeDeModificationService;
import com.qualiapproche.evaluation.service.ProgrammeAuditService;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Le programme annuel d'audit et ses demandes de modification.
 *
 * <p>Approuver ou renvoyer ne passe pas par ici : la décision se prend au moteur de circuit, comme
 * pour tout dossier, sous l'identifiant du programme ou de la demande.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(AuditUrls.PROGRAMMES)
@RequirePermissions(create = {"audit-write"}, update = {"audit-write"},
        read = {"audit-read", "audit-write", "audit-conduct", "audit-validate"})
public class ProgrammeAuditController {

    private final ProgrammeAuditService service;
    private final DemandeDeModificationService demandes;
    private final CircuitsDeLAudit circuits;

    /** Le registre des programmes, paginé en base : page (défaut 0), size (défaut 10), sort (défaut annee,desc). */
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/all")
    public ResponseEntity<Page<ProgrammeAuditDto>> lister(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.lister(pageable));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/get/{id}")
    public ResponseEntity<ProgrammeAuditDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    /** Qui approuve le programme, tel que l'administrateur l'a réglé. */
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/circuit")
    public ResponseEntity<List<EtapeDuCircuitDto>> circuit() {
        return ResponseEntity.ok(circuits.etapes(CircuitsDeLAudit.PROGRAMME));
    }

    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/create")
    public ResponseEntity<ProgrammeAuditDto> creer(@Valid @RequestBody ProgrammeAuditDto saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/update/{id}")
    public ResponseEntity<ProgrammeAuditDto> modifier(@PathVariable("id") UUID id, @Valid @RequestBody ProgrammeAuditDto saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    /** La liste entière des audits du programme : un audit absent en sort. */
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}/audits")
    public ResponseEntity<ProgrammeAuditDto> composer(@PathVariable("id") UUID id, @RequestBody List<UUID> auditIds) {
        return ResponseEntity.ok(service.composer(id, auditIds));
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}/soumettre")
    public ResponseEntity<ProgrammeAuditDto> soumettre(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.soumettre(id));
    }

    /** Les demandes de modification du programme, la plus récente d'abord. */
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/demandes-modification")
    public ResponseEntity<List<DemandeDeModificationDto>> demandes(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(demandes.duProgramme(id));
    }

    /** Le responsable d'équipe y a droit aussi, pour l'audit qu'il mène : le service le vérifie. */
    @PreAuthorize("@perm.canRead(this) and @perm.detient('audit-conduct', 'audit-write')")
    @PostMapping("/{id}/demandes-modification")
    public ResponseEntity<DemandeDeModificationDto> demander(@PathVariable("id") UUID id,
                                                             @Valid @RequestBody DemandeDeModificationDto saisie) {
        return ResponseEntity.ok(demandes.demander(id, saisie));
    }
}
