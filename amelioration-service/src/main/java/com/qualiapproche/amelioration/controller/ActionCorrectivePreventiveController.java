package com.qualiapproche.amelioration.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import org.springframework.security.access.prepost.PreAuthorize;
import com.qualiapproche.common.dto.ActionCorrectivePreventiveDto;
import com.qualiapproche.amelioration.service.ActionCorrectivePreventiveService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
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
import java.util.UUID;
import static com.qualiapproche.common.utils.ApiUrls.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(ACTION_ROOT_URL)
@RequirePermissions(
        create = {"action-corrective-write"},
        update = {"action-corrective-write"},
        read = {"action-corrective-read", "action-corrective-write", "ACTIONS_READ"},
        delete = {"action-corrective-write"}
)
public class ActionCorrectivePreventiveController {
    private final ActionCorrectivePreventiveService actionCorrectivePreventiveService;


    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping(CREATE_ACTION)
    public ResponseEntity<ActionCorrectivePreventiveDto> create(@RequestBody ActionCorrectivePreventiveDto actionCorrectivePreventiveDto) {
        ActionCorrectivePreventiveDto action = actionCorrectivePreventiveService.createAction(actionCorrectivePreventiveDto);
        return new ResponseEntity<>(action, HttpStatus.OK);
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping(UPDATE_ACTION)
    public ResponseEntity<ActionCorrectivePreventiveDto> update(@RequestBody ActionCorrectivePreventiveDto actionCorrectivePreventiveDto) {
        ActionCorrectivePreventiveDto action = actionCorrectivePreventiveService.updateAction(actionCorrectivePreventiveDto);
        return new ResponseEntity<>(action, HttpStatus.OK);
    }
    @Operation(summary = "Lister les actions correctives et préventives",
            description = "Rend le registre paginé en base : page (défaut 0), size (défaut 10), "
                    + "sort (défaut createdAt,desc ; champs : libelle, responsable, statut, type, dateDebut, dateFin, createdAt).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_ALL_ACTION)
    public ResponseEntity<Page<ActionCorrectivePreventiveDto>> getAll(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        Page<ActionCorrectivePreventiveDto> actions = actionCorrectivePreventiveService.getAlls(pageable);
        return new ResponseEntity<>(actions, HttpStatus.OK);
    }
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_ACTION_BY_ID)
    public ResponseEntity<ActionCorrectivePreventiveDto> getById(@PathVariable UUID id) {
        ActionCorrectivePreventiveDto action = actionCorrectivePreventiveService.getActionById(id);
        return new ResponseEntity<>(action, HttpStatus.OK);
    }
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping(DELETE_ACTION)
    public void deleteyId(@PathVariable UUID id) {
        actionCorrectivePreventiveService.deleteAction(id);

    }
}
