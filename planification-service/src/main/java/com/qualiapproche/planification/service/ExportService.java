package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.ExportDto;
import com.qualiapproche.planification.dto.ExportSaisie;
import com.qualiapproche.planification.dto.MaitriseDto;
import com.qualiapproche.planification.dto.TableauDeBordDto;
import com.qualiapproche.planification.entities.ExportRapport;
import com.qualiapproche.planification.enumeration.ModeleRapport;
import com.qualiapproche.planification.enumeration.StatutExport;
import com.qualiapproche.planification.repository.ExportRapportRepository;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.RenduDocument;
import com.qualiapproche.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * L'export du tableau de bord (UC-07) : la période affichée, mise en document PDF ou Word, archivée
 * sur le serveur d'objets et proposée au téléchargement.
 *
 * <p>Chaque demande est enregistrée avant la génération : un échec (rendu, serveur de fichiers)
 * reste visible avec sa raison, et se relance (exception 4a). Pas de transaction d'ensemble :
 * l'état de l'export doit survivre à l'échec de sa génération.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExportService {

    static final String[] DOSSIER = {"pilotage", "exports"};

    private final ExportRapportRepository depot;
    private final TableauDeBordService tableaux;
    private final MaitriseDuProcessusService maitrises;
    private final ProcessusService processus;
    private final ReferentielClient referentiel;
    private final RenduDocument rendu;
    private final StorageService stockage;

    /** Génère l'export de la période demandée ; le rend, prêt ou en échec. */
    public ExportDto exporter(UUID processusId, ExportSaisie saisie) {
        if (saisie == null || saisie.modele() == null || saisie.format() == null) {
            throw new BusinessException("Choisissez le contenu et le format de l'export.", HttpStatus.BAD_REQUEST);
        }
        TableauDeBordDto tableau = tableaux.tableauDeBord(processusId, saisie.exerciceId(), saisie.fenetre());
        ExportRapport export = ExportRapport.builder().structureId(processusId).exerciceId(tableau.exerciceId())
                .fenetre(tableau.fenetre().cle()).dateDebut(tableau.fenetre().debut()).dateFin(tableau.fenetre().fin())
                .modele(saisie.modele()).format(saisie.format()).statut(StatutExport.EN_COURS)
                .demandeParId(SecurityUtils.getAuteurId()).demandeParNom(SecurityUtils.getAuteurNom()).build();
        return ExportDto.de(produire(depot.save(export), tableau));
    }

    /** Relance un export en échec, sur la même période, le même contenu et le même format. */
    public ExportDto relancer(UUID id) {
        ExportRapport export = sienOuRien(id);
        if (export.getStatut() != StatutExport.ECHEC) {
            throw new BusinessException("Seul un export en échec se relance.", HttpStatus.CONFLICT);
        }
        export.setStatut(StatutExport.EN_COURS);
        export.setErreur(null);
        TableauDeBordDto tableau = tableaux.tableauDeBord(export.getStructureId(), export.getExerciceId(), export.getFenetre());
        return ExportDto.de(produire(depot.save(export), tableau));
    }

    /** Les derniers exports du processus. */
    public List<ExportDto> duProcessus(UUID processusId) {
        processus.exigerAcces(processusId);
        return depot.findTop20ByDirectionIdAndStructureIdOrderByCreatedAtDesc(DirectionCourante.exiger(), processusId).stream()
                .map(ExportDto::de).toList();
    }

    /** L'export prêt, pour le télécharger. */
    public ExportRapport pret(UUID id) {
        ExportRapport export = sienOuRien(id);
        if (export.getStatut() != StatutExport.PRET || export.getCleMinio() == null) {
            throw new BusinessException("Cet export n'est pas prêt.", HttpStatus.CONFLICT);
        }
        return export;
    }

    public InputStream contenu(ExportRapport export) {
        try {
            return stockage.downloadFile(export.getCleMinio());
        } catch (Exception e) {
            throw new BusinessException("Le fichier de l'export est momentanément illisible.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private ExportRapport produire(ExportRapport export, TableauDeBordDto tableau) {
        try {
            MaitriseDto maitrise = export.getModele().contient(ModeleRapport.Zone.Z7) ? maitrises.lire(export.getStructureId()) : null;
            ModeleDeDocument document = DocumentDuTableauDeBord.composer(tableau, maitrise, export.getModele(), enTete(),
                    LocalDate.now());
            byte[] fichier = rendu.rendre(document, export.getFormat());
            String nom = nomDuFichier(tableau, export.getFormat());
            String cle = stockage.uploadContent(fichier, nom, export.getFormat().typeMime(), DOSSIER[0], DOSSIER[1],
                    export.getStructureId().toString());
            export.setNomFichier(nom);
            export.setCleMinio(cle);
            export.setTailleOctets((long) fichier.length);
            export.setGenereLe(LocalDateTime.now());
            export.setStatut(StatutExport.PRET);
        } catch (Exception e) {
            log.warn("Export {} en échec : {}", export.getId(), e.getMessage());
            export.setStatut(StatutExport.ECHEC);
            export.setErreur("La génération a échoué : " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        return depot.save(export);
    }

    /** L'en-tête du document : le nom de l'organisation, s'il se lit ; sinon, pas d'en-tête. */
    private ModeleDeDocument.EnTete enTete() {
        try {
            StructureDto direction = referentiel.structure(DirectionCourante.exiger());
            return direction == null ? null
                    : new ModeleDeDocument.EnTete(direction.getLibelleLong(), null, direction.getEmail(), null, null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** « Tableau-de-bord_GSI_Oct-2026.pdf » : sans accents ni espaces, lisible partout. */
    static String nomDuFichier(TableauDeBordDto tableau, RenduDocument.Format format) {
        String brut = "Tableau-de-bord_" + tableau.processus().libelleCourt() + "_" + tableau.fenetre().libelle();
        String sansAccents = Normalizer.normalize(brut, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccents.replaceAll("[^A-Za-z0-9_-]+", "-").replaceAll("-{2,}", "-") + "." + format.extension();
    }

    private ExportRapport sienOuRien(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        ExportRapport export = depot.findById(id)
                .filter(e -> directionId.equals(e.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucun export ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
        processus.exigerAcces(export.getStructureId());
        return export;
    }
}
