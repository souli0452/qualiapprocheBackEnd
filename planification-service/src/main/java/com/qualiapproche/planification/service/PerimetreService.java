package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.planification.dto.PerimetreDto;
import com.qualiapproche.planification.dto.PerimetreSaisie;
import com.qualiapproche.planification.entities.Perimetre;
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

import java.util.Set;
import java.util.UUID;

/**
 * Les périmètres d'analyse (ISO 31000 §6.3.2) : ce qu'une analyse couvre, à quel niveau, pour
 * quelle période et sous la responsabilité de qui. Un périmètre utilisé ne se supprime pas :
 * il se retire, et les fiches qui le portent le gardent.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PerimetreService {

    private static final int LIBELLE_MAX = 255;
    private static final int PERIODE_MAX = 100;
    private static final Set<String> CHAMPS_TRIABLES = Set.of("libelle", "periode", "createdAt");

    private final PerimetreRepository depot;
    private final CategorieService categories;
    private final PersonnesDeLaDirection personnes;

    /** Les périmètres de la direction, actifs ou non, d'un niveau donné ou cherchés en libellé. */
    @Transactional(readOnly = true)
    public Page<PerimetreDto> lister(Boolean actifs, UUID niveauId, String recherche, Pageable pageable) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findAll(PerimetreSpecification.de(directionId, actifs, niveauId, recherche),
                        Filtres.ordonnee(pageable, Sort.by(Sort.Direction.ASC, "libelle"), CHAMPS_TRIABLES))
                .map(PerimetreDto::de);
    }

    @Transactional
    public PerimetreDto creer(PerimetreSaisie saisie) {
        Perimetre perimetre = new Perimetre();
        recopier(saisie, perimetre);
        perimetre.setActif(true);
        perimetre.setDirectionId(DirectionCourante.exiger());
        return PerimetreDto.de(depot.save(perimetre));
    }

    @Transactional
    public PerimetreDto modifier(UUID id, PerimetreSaisie saisie) {
        Perimetre perimetre = lePerimetre(id);
        recopier(saisie, perimetre);
        return PerimetreDto.de(perimetre);
    }

    /** Retirer un périmètre du select (ou le remettre) ; les fiches qui le portent le gardent. */
    @Transactional
    public PerimetreDto changerActif(UUID id, boolean actif) {
        Perimetre perimetre = lePerimetre(id);
        perimetre.setActif(actif);
        return PerimetreDto.de(perimetre);
    }

    /**
     * Le périmètre choisi pour une fiche risque : de la direction et actif — sauf si la fiche le
     * porte déjà, car un périmètre retiré reste sur les fiches qui l'avaient.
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
        if (!perimetre.isActif() && !perimetreId.equals(dejaPorteId)) {
            throw refus("Le périmètre « " + perimetre.getLibelle() + " » est retiré : choisissez-en un autre.");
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
