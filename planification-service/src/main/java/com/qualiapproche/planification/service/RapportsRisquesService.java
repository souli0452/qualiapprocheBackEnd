package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.dto.RapportDto;
import com.qualiapproche.planification.dto.RapportSaisie;
import com.qualiapproche.planification.dto.TableauDeBordRisquesDto;
import com.qualiapproche.planification.entities.MoyenMaitrise;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.entities.RapportRisques;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.FormatRapport;
import com.qualiapproche.planification.enumeration.StatutExport;
import com.qualiapproche.planification.enumeration.TypeRapport;
import com.qualiapproche.planification.repository.MoyenMaitriseRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.RapportRisquesRepository;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.RenduDocument;
import com.qualiapproche.storage.RenduTableur;
import com.qualiapproche.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Les rapports du module (UC-19 à UC-21, US-41, US-42) : aperçu, puis fichier PDF, Word ou Excel,
 * horodaté et archivé. L'aperçu et le fichier sortent du même document, avec les mêmes filtres.
 *
 * <p>Chaque demande est enregistrée avant la génération : un échec reste visible avec sa raison.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RapportsRisquesService {

    static final String[] DOSSIER = {"risques", "rapports"};

    private final RisqueService risques;
    private final ReglagesRisquesService reglages;
    private final TableauDeBordRisquesService tableaux;
    private final MoyenMaitriseRepository moyens;
    private final OpportuniteRepository opportunites;
    private final RapportRisquesRepository depot;
    private final ReferentielClient referentiel;
    private final RenduDocument rendu;
    private final StorageService stockage;
    private final CategorieService categories;

    /** Les rapports et leur disponibilité, selon les fonctionnalités actives de la direction. */
    @Transactional(readOnly = true)
    public List<CatalogueDto> catalogue() {
        ReglagesRisques seuils = reglages.deLaDirection(DirectionCourante.exiger());
        return Arrays.stream(TypeRapport.values())
                .map(t -> new CatalogueDto(t.name(), t.libelle(), seuils.active(t.fonctionnalite())
                        && seuils.active(com.qualiapproche.planification.enumeration.Fonctionnalite.RAPPORTS)))
                .toList();
    }

    /** Un rapport du catalogue et sa disponibilité. */
    public record CatalogueDto(String code, String libelle, boolean disponible) {
    }

    /** L'aperçu : le document tel que le fichier le contiendra. */
    @Transactional(readOnly = true)
    public ModeleDeDocument apercu(RapportSaisie saisie) {
        verifier(saisie, false);
        return composer(saisie, LocalDate.now());
    }

    /** Édite le rapport et l'archive ; le rend prêt, ou en échec avec sa raison. */
    public RapportDto editer(RapportSaisie saisie) {
        verifier(saisie, true);
        LocalDate au = saisie.au() == null ? LocalDate.now() : saisie.au();
        LocalDate du = saisie.du() == null ? au.minusYears(1) : saisie.du();
        FiltreRisques filtre = saisie.filtres() == null ? FiltreRisques.aucun() : saisie.filtres();
        RapportRisques rapport = RapportRisques.builder().rapport(saisie.rapport()).format(saisie.format())
                .filtres(filtre.enClair(categories.chemin(filtre.categorieId()))).periodeDebut(du).periodeFin(au).statut(StatutExport.EN_COURS)
                .demandeParId(SecurityUtils.getAuteurId()).demandeParNom(SecurityUtils.getAuteurNom()).build();
        rapport = depot.save(rapport);
        try {
            ModeleDeDocument document = composer(saisie, LocalDate.now());
            byte[] fichier = saisie.format() == FormatRapport.EXCEL ? RenduTableur.rendre(document)
                    : rendu.rendre(document, saisie.format().document());
            String nom = DocumentsDesRisques.nomDuFichier(saisie.rapport(), LocalDate.now(), saisie.format().extension());
            String cle = stockage.uploadContent(fichier, nom, saisie.format().typeMime(), DOSSIER[0], DOSSIER[1],
                    String.valueOf(rapport.getDirectionId()));
            rapport.setNomFichier(nom);
            rapport.setCleMinio(cle);
            rapport.setTailleOctets((long) fichier.length);
            rapport.setGenereLe(LocalDateTime.now());
            rapport.setStatut(StatutExport.PRET);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Rapport {} en échec : {}", rapport.getId(), e.getMessage());
            rapport.setStatut(StatutExport.ECHEC);
            rapport.setErreur("La génération a échoué : " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
        return RapportDto.de(depot.save(rapport));
    }

    /** Les derniers rapports édités dans la direction. */
    @Transactional(readOnly = true)
    public List<RapportDto> derniers() {
        return depot.findTop30ByDirectionIdOrderByCreatedAtDesc(DirectionCourante.exiger()).stream().map(RapportDto::de).toList();
    }

    /** Le rapport prêt, pour le télécharger. */
    @Transactional(readOnly = true)
    public RapportRisques pret(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        RapportRisques rapport = depot.findById(id).filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucun rapport ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
        if (rapport.getStatut() != StatutExport.PRET || rapport.getCleMinio() == null) {
            throw new BusinessException("Ce rapport n'est pas prêt.", HttpStatus.CONFLICT);
        }
        return rapport;
    }

    public InputStream contenu(RapportRisques rapport) {
        try {
            return stockage.downloadFile(rapport.getCleMinio());
        } catch (Exception e) {
            throw new BusinessException("Le fichier du rapport est momentanément illisible.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private ModeleDeDocument composer(RapportSaisie saisie, LocalDate edition) {
        UUID directionId = DirectionCourante.exiger();
        ReglagesRisques seuils = reglages.deLaDirection(directionId);
        FiltreRisques filtre = saisie.filtres() == null ? FiltreRisques.aucun() : saisie.filtres();
        LocalDate au = saisie.au() == null ? edition : saisie.au();
        LocalDate du = saisie.du() == null ? au.minusYears(1) : saisie.du();
        List<Risque> retenus = risques.selection(filtre);
        Map<UUID, List<MoyenMaitrise>> moyensParRisque = saisie.rapport() == TypeRapport.EVALUATION && !retenus.isEmpty()
                ? moyens.findAllByRisqueIdIn(retenus.stream().map(Risque::getId).toList()).stream()
                        .collect(Collectors.groupingBy(MoyenMaitrise::getRisqueId))
                : Map.of();
        List<Opportunite> opps = saisie.rapport() == TypeRapport.REGISTRE_OPPORTUNITES
                || saisie.rapport() == TypeRapport.REVUE_DIRECTION ? opportunitesDe(directionId, filtre) : List.of();
        TableauDeBordRisquesDto synthese = saisie.rapport() == TypeRapport.CARTOGRAPHIE
                || saisie.rapport() == TypeRapport.REVUE_DIRECTION ? tableaux.tableauDeBord(filtre) : null;
        return DocumentsDesRisques.composer(new DocumentsDesRisques.Contenu(saisie.rapport(), filtre, seuils, retenus,
                moyensParRisque, opps, synthese, du, au, edition, SecurityUtils.getAuteurNom(), enTete(directionId),
                filtre.enClair(categories.chemin(filtre.categorieId()))));
    }

    private List<Opportunite> opportunitesDe(UUID directionId, FiltreRisques filtre) {
        List<Opportunite> liste = filtre.processusId() == null
                ? opportunites.findAllByDirectionIdOrderByReferenceDesc(directionId)
                : opportunites.findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(directionId, filtre.processusId());
        java.util.Set<UUID> retenues = filtre.categorieId() == null ? null
                : categories.etSesSousCategories(filtre.categorieId());
        return retenues == null ? liste
                : liste.stream().filter(o -> o.getCategorieId() != null && retenues.contains(o.getCategorieId())).toList();
    }

    private void verifier(RapportSaisie saisie, boolean fichier) {
        if (saisie == null || saisie.rapport() == null || fichier && saisie.format() == null) {
            throw new BusinessException("Choisissez le rapport" + (fichier ? " et son format." : "."), HttpStatus.BAD_REQUEST);
        }
        if (saisie.du() != null && saisie.au() != null && saisie.du().isAfter(saisie.au())) {
            throw new BusinessException("La période commence avant de finir.", HttpStatus.BAD_REQUEST);
        }
        if (saisie.rapport() == TypeRapport.CARTOGRAPHIE && saisie.format() == FormatRapport.WORD) {
            throw new BusinessException("La cartographie s'exporte en PDF ou en Excel.", HttpStatus.BAD_REQUEST);
        }
        ReglagesRisques seuils = reglages.deLaDirection(DirectionCourante.exiger());
        if (!seuils.active(saisie.rapport().fonctionnalite())
                || !seuils.active(com.qualiapproche.planification.enumeration.Fonctionnalite.RAPPORTS)) {
            throw new BusinessException("Le rapport « " + saisie.rapport().libelle()
                    + " » n'est pas disponible : sa fonctionnalité n'est pas activée.", HttpStatus.CONFLICT);
        }
    }

    /** L'en-tête : le nom de l'organisation, s'il se lit ; sinon, pas d'en-tête. */
    private ModeleDeDocument.EnTete enTete(UUID directionId) {
        try {
            StructureDto direction = referentiel.structure(directionId);
            return direction == null ? null
                    : new ModeleDeDocument.EnTete(direction.getLibelleLong(), null, direction.getEmail(), null, null);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
