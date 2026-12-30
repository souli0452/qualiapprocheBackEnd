package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.planification.dto.PerimetreDto;
import com.qualiapproche.planification.dto.PerimetreSaisie;
import com.qualiapproche.planification.entities.Perimetre;
import com.qualiapproche.planification.enumeration.StatutPerimetre;
import com.qualiapproche.planification.numerotation.NumerotationDesPerimetres;
import com.qualiapproche.planification.repository.PerimetreRepository;
import com.qualiapproche.planification.repository.PerimetreSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Les périmètres d'analyse (ISO 31000 §6.3.2) : ce qu'une analyse couvre, à quel niveau, pour
 * quelle période et sous la responsabilité de qui. Cycle de vie : un périmètre naît « En
 * préparation », passe « Actif », puis se clôt — il ne se supprime pas, et les fiches qui le
 * portent gardent le lien (règles PA-04 et PA-06 du complément au diagramme de classes).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PerimetreService {

    private static final int LIBELLE_MAX = 255;
    private static final int PERIODE_MAX = 100;
    private static final Set<String> CHAMPS_TRIABLES = Set.of("reference", "libelle", "periode", "createdAt");

    private final PerimetreRepository depot;
    private final CategorieService categories;
    private final PersonnesDeLaDirection personnes;
    private final NumerotationDesPerimetres numerotation;

    /** Les périmètres de la direction, d'un statut donné ou tous, d'un niveau donné ou cherchés en libellé. */
    @Transactional(readOnly = true)
    public Page<PerimetreDto> lister(StatutPerimetre statut, UUID niveauId, String recherche, Pageable pageable) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findAll(PerimetreSpecification.de(directionId, statut, niveauId, recherche),
                        Filtres.ordonnee(pageable, Sort.by(Sort.Direction.ASC, "reference"), CHAMPS_TRIABLES))
                .map(PerimetreDto::de);
    }

    /** Le périmètre, pour une fiche. */
    @Transactional(readOnly = true)
    public PerimetreDto lire(UUID id) {
        return PerimetreDto.de(lePerimetre(id));
    }

    /** La création : référence attribuée par le système, statut « En préparation ». */
    @Transactional
    public PerimetreDto creer(PerimetreSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        Perimetre perimetre = new Perimetre();
        recopier(saisie, perimetre);
        perimetre.setDirectionId(directionId);
        perimetre.setReference(numerotation.perimetre(directionId, LocalDate.now().getYear()));
        return PerimetreDto.de(depot.save(perimetre));
    }

    @Transactional
    public PerimetreDto modifier(UUID id, PerimetreSaisie saisie) {
        Perimetre perimetre = lePerimetre(id);
        recopier(saisie, perimetre);
        return PerimetreDto.de(perimetre);
    }

    /** Activer : le périmètre devient proposable sur les fiches risque. */
    @Transactional
    public PerimetreDto activer(UUID id) {
        Perimetre perimetre = lePerimetre(id);
        if (perimetre.getStatut() == StatutPerimetre.ACTIF) {
            throw refus("Le périmètre « " + perimetre.getLibelle() + " » est déjà actif.");
        }
        perimetre.setStatut(StatutPerimetre.ACTIF);
        return PerimetreDto.de(perimetre);
    }

    /** Clore : le périmètre ne se propose plus ; les fiches qui le portent gardent le lien. */
    @Transactional
    public PerimetreDto clore(UUID id) {
        Perimetre perimetre = lePerimetre(id);
        if (perimetre.getStatut() == StatutPerimetre.CLOS) {
            throw refus("Le périmètre « " + perimetre.getLibelle() + " » est déjà clos.");
        }
        perimetre.setStatut(StatutPerimetre.CLOS);
        return PerimetreDto.de(perimetre);
    }

    /**
     * Le périmètre choisi pour une fiche risque : de la direction et actif — sauf si la fiche le
     * porte déjà, car un périmètre clôturé reste sur les fiches qui l'avaient (PA-05, PA-06).
     *
     * @return le périmètre, nul si aucun n'est choisi
     */
    @Transactional(readOnly = true)
    public Perimetre exiger(UUID perimetreId, UUID dejaPorteId) {
        if (perimetreId == null) {
            return null;
        }
        UUID directionId = DirectionCourante.exiger();
        Perimetre perimetre = depot.findById(perimetreId).filter(p -> directionId.equals(p.getDirectionId()))
                .orElseThrow(() -> refus("Ce périmètre n'existe pas dans votre organisation."));
        if (perimetre.getStatut() != StatutPerimetre.ACTIF && !perimetreId.equals(dejaPorteId)) {
            throw refus("Le périmètre « " + perimetre.getLibelle() + " » n'est pas actif : choisissez-en un autre.");
        }
        return perimetre;
    }

    /** Le périmètre de la direction, ou un refus. */
    private Perimetre lePerimetre(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id).filter(p -> directionId.equals(p.getDirectionId()))
                .orElseThrow(() -> refus("Ce périmètre n'existe pas dans votre organisation."));
    }

    private void recopier(PerimetreSaisie saisie, Perimetre cible) {
        if (saisie == null) {
            throw refus("Le périmètre est obligatoire.");
        }
        String libelle = texte(saisie.libelle());
        if (libelle == null) {
            throw refus("Le libellé du périmètre est obligatoire.");
        }
        cible.setLibelle(borne(libelle, LIBELLE_MAX, "Le libellé"));
        if (saisie.niveauId() == null) {
            throw refus("Le niveau du périmètre est obligatoire (une sous-catégorie de risques).");
        }
        cible.setNiveau(categories.exigerSousCategoriePourPerimetre(saisie.niveauId()));
        cible.setResponsableId(texte(saisie.responsableId()));
        if (cible.getResponsableId() == null) {
            throw refus("Le responsable du périmètre est obligatoire.");
        }
        cible.setResponsableNom(nomOuAnnuaire(cible.getResponsableId(), saisie.responsableNom()));
        cible.setInclusions(texte(saisie.inclusions()));
        cible.setExclusions(texte(saisie.exclusions()));
        cible.setPeriode(borne(texte(saisie.periode()), PERIODE_MAX, "La période"));
    }

    /** Le nom saisi s'il y en a un, sinon celui que l'annuaire connaît ; rien sans identifiant. */
    private String nomOuAnnuaire(String utilisateurId, String nomSaisi) {
        if (utilisateurId == null) {
            return null;
        }
        String saisi = texte(nomSaisi);
        return saisi != null ? saisi : personnes.nomOuRien(utilisateurId);
    }

    private static String borne(String valeur, int max, String champ) {
        if (valeur != null && valeur.length() > max) {
            throw refus(champ + " tient en " + max + " caractères.");
        }
        return valeur;
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
