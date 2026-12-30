package com.qualiapproche.amelioration.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import org.springframework.security.access.prepost.PreAuthorize;
import com.qualiapproche.common.dto.EfficaciteDto;
import com.qualiapproche.amelioration.service.EfficaciteService;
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
@RequestMapping(EFFICACITE_ROOT_URL)
@RequirePermissions(
        create = {"efficacite-write"},
        update = {"efficacite-write"},
        read = {"efficacite-read", "efficacite-write", "ACTIONS_READ"},
        delete = {"efficacite-write"}
)
public class EfficaciteController {

    private final EfficaciteService efficaciteService;

    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping(CREATE_EFFICACITE)
    public ResponseEntity<EfficaciteDto> create(@RequestBody EfficaciteDto efficaciteDto) {
        EfficaciteDto efficaciteDto1 = efficaciteService.create(efficaciteDto);
        return new ResponseEntity<>(efficaciteDto1, HttpStatus.OK);
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping(UPDATE_EFFICACITE)
    public ResponseEntity<EfficaciteDto> update(@RequestBody EfficaciteDto efficaciteDto) {
        EfficaciteDto efficaciteDto1 = efficaciteService.update(efficaciteDto);
        return new ResponseEntity<>(efficaciteDto1, HttpStatus.OK);
    }

    @Operation(summary = "Lister les efficacités",
            description = "Rend le référentiel paginé en base : page (défaut 0), size (défaut 10), "
                    + "sort (défaut createdAt,desc ; champs : libelle, description, createdAt).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_ALL_EFFICACITE)
    public ResponseEntity<Page<EfficaciteDto>> allEfficacites(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        Page<EfficaciteDto> efficaciteDtos = efficaciteService.getAll(pageable);
        return new ResponseEntity<>(efficaciteDtos, HttpStatus.OK);
    }
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_EFFICACITE_BY_ID)
    public ResponseEntity<EfficaciteDto> getEfficaciteById(@PathVariable UUID id) {
        EfficaciteDto efficaciteDto = efficaciteService.getById(id);
        return new ResponseEntity<>(efficaciteDto, HttpStatus.OK);
    }
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping(DELETE_EFFICACITE)
    public void deleteyId(@PathVariable UUID id) {
        efficaciteService.delete(id);
    }
}
