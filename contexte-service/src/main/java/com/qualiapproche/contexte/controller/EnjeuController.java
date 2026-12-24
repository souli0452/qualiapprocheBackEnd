package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.dto.ArchivageSaisie;
import com.qualiapproche.contexte.dto.DoublonDto;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.EnjeuResumeDto;
import com.qualiapproche.contexte.dto.EnjeuSaisie;
import com.qualiapproche.contexte.dto.FiltreEnjeux;
import com.qualiapproche.contexte.dto.LigneDeJournalDto;
import com.qualiapproche.contexte.dto.ValeurDto;
import com.qualiapproche.contexte.enumeration.AxeClimat;
import com.qualiapproche.contexte.enumeration.ConclusionAxe;
import com.qualiapproche.contexte.enumeration.DecisionDeRevue;
import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.MethodeVerification;
import com.qualiapproche.contexte.enumeration.NatureDuLien;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatEfficacite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutClimat;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.enumeration.TypeActionEnjeu;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.enumeration.TypeMethode;
import com.qualiapproche.contexte.enumeration.TypeRevue;
import com.qualiapproche.contexte.service.EnjeuService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Le registre des enjeux internes et externes. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux")
@Tag(name = "Enjeux — registre")
@RequirePermissions(
        create = {PermissionsEnjeux.SOUMISSION, PermissionsEnjeux.GESTION},
        update = {PermissionsEnjeux.SOUMISSION, PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        read = {PermissionsEnjeux.LECTURE},
        delete = {PermissionsEnjeux.SOUMISSION, PermissionsEnjeux.GESTION}
)
public class EnjeuController {

    private final EnjeuService service;

    @Operation(summary = "Le registre, filtré et paginé",
            description = "Les archivés sont masqués sauf archives=true ; les confidentiels, sauf pour qui peut les voir.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<EnjeuResumeDto>> registre(
            @RequestParam(value = "texte", required = false) String texte,
            @RequestParam(value = "statut", required = false) List<StatutEnjeu> statuts,
            @RequestParam(value = "type", required = false) TypeEnjeu type,
            @RequestParam(value = "categorieId", required = false) UUID categorieId,
            @RequestParam(value = "sens", required = false) SensInfluence sens,
            @RequestParam(value = "priorite", required = false) Priorite priorite,
            @RequestParam(value = "processusId", required = false) UUID processusId,
            @RequestParam(value = "responsableId", required = false) String responsableId,
            @RequestParam(value = "lieClimat", required = false) Boolean lieClimat,
            @RequestParam(value = "revueEnRetard", required = false) Boolean revueEnRetard,
            @RequestParam(value = "archives", defaultValue = "false") boolean archives,
            @PageableDefault(size = 20) Pageable page) {
        return ResponseEntity.ok(service.registre(new FiltreEnjeux(texte, statuts, type, categorieId, sens, priorite,
                processusId, responsableId, lieClimat, revueEnRetard, archives), page));
    }

    @Operation(summary = "Les listes de valeurs du formulaire")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/listes")
    public ResponseEntity<Map<String, List<ValeurDto>>> listes() {
        Map<String, List<ValeurDto>> listes = new LinkedHashMap<>();
        listes.put("types", ValeurDto.toutes(TypeEnjeu.values()));
        listes.put("sens", ValeurDto.toutes(SensInfluence.values()));
        listes.put("origines", ValeurDto.toutes(OrigineEnjeu.values()));
        listes.put("horizons", ValeurDto.toutes(Horizon.values()));
        listes.put("tendances", ValeurDto.toutes(Tendance.values()));
        listes.put("statuts", ValeurDto.toutes(StatutEnjeu.values()));
        listes.put("priorites", ValeurDto.toutes(Priorite.values()));
        listes.put("methodesEvaluation", ValeurDto.toutes(TypeMethode.values()));
        listes.put("decisions", ValeurDto.toutes(NiveauPertinence.values()));
        listes.put("strategies", ValeurDto.toutes(StrategieReponse.values()));
        listes.put("typesAction", ValeurDto.toutes(TypeActionEnjeu.values()));
        listes.put("methodesVerification", ValeurDto.toutes(MethodeVerification.values()));
        listes.put("frequencesSuivi", ValeurDto.toutes(FrequenceSuivi.values()));
        listes.put("statutsAction", Arrays.stream(StatutAction.values()).map(s -> new ValeurDto(s.name(), s.libelle())).toList());
        listes.put("resultatsEfficacite", ValeurDto.toutes(ResultatEfficacite.values()));
        listes.put("typesRevue", ValeurDto.toutes(TypeRevue.values()));
        listes.put("decisionsRevue", ValeurDto.toutes(DecisionDeRevue.values()));
        listes.put("axesClimat", ValeurDto.toutes(AxeClimat.values()));
        listes.put("conclusionsAxe", ValeurDto.toutes(ConclusionAxe.values()));
        listes.put("statutsClimat", ValeurDto.toutes(StatutClimat.values()));
        listes.put("typesElementLie", ValeurDto.toutes(TypeElementLie.values()));
        listes.put("naturesLien", ValeurDto.toutes(NatureDuLien.values()));
        return ResponseEntity.ok(listes);
    }

    @Operation(summary = "Les enjeux d'intitulé voisin", description = "Un avertissement pendant la saisie : rien n'est bloqué.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/doublons")
    public ResponseEntity<List<DoublonDto>> doublons(@RequestParam("intitule") String intitule,
                                                     @RequestParam(value = "sauf", required = false) UUID sauf) {
        return ResponseEntity.ok(service.doublons(intitule, sauf));
    }

    @Operation(summary = "Lire la fiche d'un enjeu",
            description = "Elle dit aussi ce qui manque pour avancer et ce que l'appelant peut faire.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}")
    public ResponseEntity<EnjeuDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "L'historique d'un enjeu", description = "Créations, modifications, évaluations et décisions.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/historique")
    public ResponseEntity<List<LigneDeJournalDto>> historique(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.historique(id));
    }

    @Operation(summary = "Créer un enjeu au brouillon", description = "Un intitulé de 10 caractères et un type suffisent.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<EnjeuDto> creer(@RequestBody EnjeuSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(saisie));
    }

    @Operation(summary = "Modifier un brouillon, un enjeu en évaluation ou en revue", description = "La fiche entière est attendue.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<EnjeuDto> modifier(@PathVariable("id") UUID id, @RequestBody EnjeuSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Supprimer un brouillon jamais soumis")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> supprimer(@PathVariable("id") UUID id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Archiver un enjeu validé ou rejeté, avec son motif")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/archivage")
    public ResponseEntity<EnjeuDto> archiver(@PathVariable("id") UUID id, @RequestBody ArchivageSaisie saisie) {
        return ResponseEntity.ok(service.archiver(id, saisie.motif()));
    }
}
