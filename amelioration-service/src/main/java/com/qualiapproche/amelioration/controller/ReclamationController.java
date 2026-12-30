package com.qualiapproche.amelioration.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import org.springframework.security.access.prepost.PreAuthorize;
import com.qualiapproche.common.dto.ReclamationDto;
import com.qualiapproche.amelioration.service.ReclamationService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

import static com.qualiapproche.common.utils.ApiUrls.*;

@RequestMapping(RECLAMATION_ROOT_URL)
@RestController
@Tag(name = "Réclamations", description = "Gestion des réclamations clients et internes")
@RequirePermissions(
        create = {"reclamation-write", "SUBMIT_RECLAMATION"},
        update = {"reclamation-write", "SUBMIT_RECLAMATION"},
        read = {"reclamation-read", "reclamation-write", "RECLAMATION_READ", "SUBMIT_RECLAMATION"},
        delete = {"reclamation-write", "SUBMIT_RECLAMATION"}
)
public class ReclamationController {

    @Autowired
    private ReclamationService reclamationService;

    /*-----------------------------------------------------------------------/
    /               Méthode de création d'une Reclamation               /
    /-----------------------------------------------------------------------*/
    @Operation(summary = "Créer une réclamation", description = "Enregistre une nouvelle réclamation dans le système")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping(CREATE_RECLAMATION)
    public ResponseEntity<ReclamationDto> create(@RequestBody ReclamationDto reclamationDto) {
        ReclamationDto reclamation = reclamationService.create(reclamationDto);
        return new ResponseEntity<>(reclamation, HttpStatus.OK);
    }

    /*-----------------------------------------------------------------------/
    /              Méthode de mise à jour d'une Reclamation               /
    /-----------------------------------------------------------------------*/
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping(UPDATE_RECLAMATION)
    public ResponseEntity<ReclamationDto> update(@RequestBody ReclamationDto reclamationDto) {
        ReclamationDto reclamation = reclamationService.update(reclamationDto);
        return new ResponseEntity<>(reclamation, HttpStatus.OK);
    }

    /*-----------------------------------------------------------------------/
    /      Méthode de récupération de toutes les Reclamations                /
    /-----------------------------------------------------------------------*/
    @Operation(summary = "Lister les réclamations",
            description = "Rend le registre paginé en base : page (défaut 0), size (défaut 10), "
                    + "sort (défaut createdAt,desc ; champs : numeroReference, nomDemendeur, dateReclamation, createdAt).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_ALL_RECLAMATION)
    public ResponseEntity<Page<ReclamationDto>> allReclamations(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        Page<ReclamationDto> reclamation = reclamationService.allReclamations(pageable);
        return new ResponseEntity<>(reclamation, HttpStatus.OK);
    }

    /*-----------------------------------------------------------------------/
    /       Méthode de récupération d'une Reclamation par son ID             /
    /-----------------------------------------------------------------------*/
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_RECLAMATION_BY_ID)
    public ResponseEntity<ReclamationDto> getReclamationById(@PathVariable UUID id) {
        ReclamationDto reclamation = reclamationService.getReclamationById(id);
        return new ResponseEntity<>(reclamation, HttpStatus.OK);
    }

    /*-----------------------------------------------------------------------/
    /                Méthode de suppression d'une Reclamation                /
    /-----------------------------------------------------------------------*/
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping(DELETE_RECLAMATION)
    public void deleteById(@PathVariable UUID id) {
        reclamationService.delete(id);
    }
}
