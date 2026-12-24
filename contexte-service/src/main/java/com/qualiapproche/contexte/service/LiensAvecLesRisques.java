package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.contexte.client.RisquesClient;
import com.qualiapproche.contexte.dto.ElementLieDto;
import com.qualiapproche.contexte.dto.LienRisqueSaisie;
import com.qualiapproche.contexte.dto.LiensRisquesDto;
import com.qualiapproche.contexte.dto.PropositionRisqueDto;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NatureDuLien;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.utils.Saisie;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Les risques et opportunités qui découlent des enjeux. Ils vivent au module Risques, liens compris :
 * celui-ci les lit et les demande, sans en garder copie (RG-ENJ-070 à 076).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LiensAvecLesRisques {

    static final String INDISPONIBLE = "Le module Risques est temporairement indisponible.";

    private static final int JUSTIFICATION_MAX = 1000;
    private static final String CREER_UN_RISQUE = "RSK_SUBMIT";

    private final RisquesClient risques;
    private final AccesAuxEnjeux acces;
    private final CategorieRepository categories;
    private final PermissionChecker perm;
    private final Journal journal;

    /** Un enjeu se consulte même si le module Risques ne répond pas : seul cet onglet le dit. */
    @Transactional(readOnly = true)
    public LiensRisquesDto liste(UUID enjeuId) {
        Enjeu enjeu = acces.exiger(enjeuId);
        return parEnjeu(enjeu.getDirectionId())
                .map(liens -> new LiensRisquesDto(true, null, liens.getOrDefault(enjeuId, List.of())))
                .orElseGet(() -> new LiensRisquesDto(false, INDISPONIBLE, List.of()));
    }

    /** Les éléments liés, enjeu par enjeu ; vide si le module Risques ne répond pas. */
    public Optional<Map<UUID, List<ElementLieDto>>> parEnjeu(UUID directionId) {
        try {
            return Optional.of(RelaisDeLUtilisateur.auNomDuService(() -> risques.liens(directionId)).liens().stream()
                    .collect(Collectors.groupingBy(RisquesClient.LienPublie::enjeuId,
                            Collectors.mapping(LiensAvecLesRisques::versDto, Collectors.toList()))));
        } catch (RuntimeException e) {
            log.warn("Risques et opportunités de la direction {} non lus : {}", directionId, e.getMessage());
            return Optional.empty();
        }
    }

    /** Lie un risque ou une opportunité existant ; le module Risques tient le lien, et l'inscrit aussi de son côté. */
    @Transactional
    public LiensRisquesDto lier(UUID enjeuId, LienRisqueSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        if (enjeu.isArchive() || enjeu.getStatut() == StatutEnjeu.REJETE || enjeu.getDateDerniereRevue() == null) {
            throw Saisie.conflit("Un enjeu se lie aux risques une fois validé, tant qu'il n'est pas archivé.");
        }
        if (saisie.type() == null || saisie.elementId() == null) {
            throw Saisie.refus("Choisissez le risque ou l'opportunité à lier.");
        }
        NatureDuLien nature = saisie.nature() == null ? NatureDuLien.DECOULE_DE : saisie.nature();
        String justification = Saisie.borne(saisie.justification(), JUSTIFICATION_MAX, "La justification du lien");
        try {
            risques.lier(new RisquesClient.LienDemande(enjeuId, saisie.type().name(), saisie.elementId(), nature.chezLesRisques(),
                    justification != null ? justification : nature.libelle() + " " + enjeu.getReference()));
        } catch (FeignException.NotFound e) {
            throw Saisie.introuvable("Ce risque ou cette opportunité n'existe pas, ou l'enjeu n'est pas encore connu du module Risques.");
        } catch (FeignException.Conflict e) {
            throw Saisie.conflit("Ce lien existe déjà.");
        } catch (FeignException.Forbidden e) {
            throw new BusinessException("Lier un risque demande de pouvoir consulter le registre des risques.", HttpStatus.FORBIDDEN);
        } catch (FeignException e) {
            throw indisponible(e, "le lien n'a pas été créé");
        }
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, "lien." + saisie.type().name().toLowerCase(Locale.ROOT),
                null, nature.libelle() + " : " + saisie.elementId());
        return liste(enjeuId);
    }

    /** De quoi ouvrir l'assistant du module Risques ; la fiche naît là-bas, si quelqu'un l'y soumet. */
    @Transactional(readOnly = true)
    public PropositionRisqueDto proposer(UUID enjeuId, TypeElementLie type) {
        Enjeu e = acces.exiger(enjeuId);
        if (!perm.detient(CREER_UN_RISQUE)) {
            throw new BusinessException("Proposer un risque ou une opportunité demande de pouvoir en déclarer.", HttpStatus.FORBIDDEN);
        }
        if (e.isArchive() || e.getStatut() == StatutEnjeu.REJETE) {
            throw Saisie.conflit("Un enjeu archivé ou rejeté ne fait plus naître de risque.");
        }
        TypeElementLie retenu = type != null ? type
                : e.getSens() == SensInfluence.FAVORABLE ? TypeElementLie.OPPORTUNITE : TypeElementLie.RISQUE;
        StructureConcernee processus = e.getProcessus().stream().findFirst().orElse(null);
        String categorie = e.getCategorieId() == null ? null
                : categories.findById(e.getCategorieId()).map(Categorie::getLibelle).orElse(null);
        return new PropositionRisqueDto(retenu, "ENJEU", e.getId(), e.getReference(), e.getIntitule(),
                e.getInfluence() != null ? e.getInfluence() : e.getDescription(),
                processus == null ? null : processus.structureId(), processus == null ? null : processus.libelle(), categorie,
                NatureDuLien.DECOULE_DE);
    }

    /** Le libellé d'un risque ou d'une opportunité de la direction, vérifié au registre des risques. */
    String exigerElement(TypeElementLie type, UUID id, UUID directionId) {
        try {
            RisquesClient.LienPublie element = RelaisDeLUtilisateur.auNomDuService(
                    () -> risques.element(type.name(), id, directionId));
            return element.reference() + " — " + element.intitule();
        } catch (FeignException.NotFound e) {
            throw Saisie.refus("Aucun élément « " + type.libelle() + " » de votre organisation ne porte cet identifiant : " + id);
        } catch (FeignException e) {
            throw indisponible(e, "rien n'a été enregistré");
        }
    }

    /** Un échec annule la fusion : l'enjeu absorbé, une fois archivé, perdrait ses liens. */
    void transferer(Enjeu absorbe, Enjeu cible) {
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                risques.transferer(cible.getDirectionId(), absorbe.getId(), cible.getId());
                return null;
            });
        } catch (FeignException.Conflict e) {
            throw Saisie.conflit("L'enjeu " + cible.getReference() + " n'est pas encore connu du module Risques, qui ne peut pas lui "
                    + "reporter les liens de " + absorbe.getReference() + " : validez-le d'abord.");
        } catch (FeignException e) {
            throw indisponible(e, "la fusion n'a pas eu lieu");
        }
    }

    private static ElementLieDto versDto(RisquesClient.LienPublie l) {
        NatureDuLien nature = NatureDuLien.lire(l.nature());
        return new ElementLieDto(TypeElementLie.valueOf(l.type()), l.elementId(), l.reference(), l.intitule(), l.statut(),
                l.niveau(), l.critique(), l.termine(), l.processus(), nature, nature == null ? null : nature.libelle());
    }

    private static BusinessException indisponible(FeignException e, String consequence) {
        log.error("Module Risques en échec : {}", e.getMessage());
        return new BusinessException(INDISPONIBLE + " Réessayez : " + consequence + ".", HttpStatus.SERVICE_UNAVAILABLE);
    }
}
