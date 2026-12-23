package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.ClotureSaisie;
import com.qualiapproche.planification.dto.HabilitationDto;
import com.qualiapproche.planification.dto.NominationSaisie;
import com.qualiapproche.planification.dto.PiloteChange;
import com.qualiapproche.planification.dto.RemplacementSaisie;
import com.qualiapproche.planification.entities.HabilitationProcessus;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.MotifFin;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import com.qualiapproche.planification.repository.HabilitationProcessusRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Désigner le pilote et les copilotes de chaque processus (UC-20).
 *
 * <ul>
 *   <li>une nomination prend effet le jour même et ne se supprime pas : elle se clôt ;</li>
 *   <li>un processus a au plus un pilote en cours : le changer passe par le remplacement, qui clôt
 *       l'ancien et nomme le nouveau dans la même transaction — jamais sans pilote, jamais deux ;</li>
 *   <li>la personne et le processus sont vérifiés auprès de l'annuaire et du référentiel : ils
 *       existent, et sont de la direction de qui nomme ;</li>
 *   <li>la base tient les mêmes règles (V8) : deux nominations simultanées ne passent pas toutes
 *       les deux, la seconde est refusée en 409.</li>
 * </ul>
 */
@Service
public class HabilitationService {

    static final String TYPE_JOURNAL = "HABILITATION";

    private final HabilitationProcessusRepository depot;
    private final ProcessusService processus;
    private final PersonnesDeLaDirection personnes;
    private final Journal journal;
    private final Cloche cloche;
    private final ApplicationEventPublisher evenements;

    public HabilitationService(HabilitationProcessusRepository depot, ProcessusService processus, PersonnesDeLaDirection personnes,
                               Journal journal, Cloche cloche, ApplicationEventPublisher evenements) {
        this.depot = depot;
        this.processus = processus;
        this.personnes = personnes;
        this.journal = journal;
        this.cloche = cloche;
        this.evenements = evenements;
    }

    /** Les habilitations de la direction, ou d'un processus ; en cours seulement, ou avec l'historique. */
    @Transactional(readOnly = true)
    public List<HabilitationDto> lister(UUID structureId, boolean enCoursSeulement) {
        UUID directionId = DirectionCourante.exiger();
        List<HabilitationProcessus> liste;
        if (structureId != null) {
            liste = depot.findAllByDirectionIdAndStructureIdOrderByDateDebutDescCreatedAtDesc(directionId, structureId);
            if (enCoursSeulement) {
                liste = liste.stream().filter(HabilitationProcessus::enCours).toList();
            }
        } else {
            liste = enCoursSeulement
                    ? depot.findAllByDirectionIdAndDateFinIsNullOrderByStructureLibelleAscRoleAscUtilisateurNomAsc(directionId)
                    : depot.findAllByDirectionIdOrderByStructureLibelleAscRoleAscUtilisateurNomAsc(directionId);
        }
        return liste.stream().map(HabilitationDto::de).toList();
    }

    /** Nomme une personne pilote ou copilote d'un processus. Un processus qui a déjà son pilote passe par le remplacement. */
    @Transactional
    public HabilitationDto nommer(NominationSaisie saisie) {
        if (saisie == null || saisie.utilisateurId() == null || saisie.utilisateurId().isBlank()
                || saisie.structureId() == null || saisie.role() == null) {
            throw refus("La personne, le processus et le rôle sont obligatoires.");
        }
        if (saisie.role() == RoleSurLeProcessus.CONSULTATION) {
            throw refus("Le rôle est PILOTE ou COPILOTE : la consultation ne se nomme pas, elle vient de la portée.");
        }
        StructureDto leProcessus = processusDeMaDirection(saisie.structureId());
        PersonnesDeLaDirection.Personne personne = personnes.exiger(saisie.utilisateurId().strip(), processus.directionDe(leProcessus));

        depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(leProcessus.getId(), personne.id()).ifPresent(deja -> {
            throw conflit(personne.nom() + " est déjà " + libelle(deja.getRole()) + " de ce processus.");
        });
        if (saisie.role() == RoleSurLeProcessus.PILOTE) {
            depot.findByStructureIdAndRoleAndDateFinIsNull(leProcessus.getId(), RoleSurLeProcessus.PILOTE).ifPresent(pilote -> {
                throw conflit("Le processus a déjà un pilote : " + pilote.getUtilisateurNom()
                        + ". Remplacez-le plutôt que d'en nommer un second.");
            });
        }
        HabilitationProcessus nommee = enregistrer(nouvelle(personne, leProcessus, saisie.role()));
        journal.creation(objet(nommee));
        prevenir(nommee);
        if (nommee.getRole() == RoleSurLeProcessus.PILOTE) {
            piloteChange(nommee.getDirectionId(), nommee.getStructureId(), nommee.getUtilisateurId());
        }
        return HabilitationDto.de(nommee);
    }

    /**
     * Remplace le pilote d'un processus : l'ancien est clos (REMPLACEMENT) et le nouveau nommé, dans
     * la même transaction. Le nouveau, s'il était copilote du processus, cesse de l'être. Sans pilote
     * en cours, c'est une simple nomination.
     */
    @Transactional
    public HabilitationDto remplacerLePilote(UUID structureId, RemplacementSaisie saisie) {
        if (structureId == null || saisie == null || saisie.utilisateurId() == null || saisie.utilisateurId().isBlank()) {
            throw refus("Le processus et le nouveau pilote sont obligatoires.");
        }
        StructureDto leProcessus = processusDeMaDirection(structureId);
        PersonnesDeLaDirection.Personne personne = personnes.exiger(saisie.utilisateurId().strip(), processus.directionDe(leProcessus));
        LocalDate aujourdhui = LocalDate.now();

        depot.findByStructureIdAndRoleAndDateFinIsNull(structureId, RoleSurLeProcessus.PILOTE).ifPresent(ancien -> {
            if (Objects.equals(ancien.getUtilisateurId(), personne.id())) {
                throw conflit(personne.nom() + " est déjà le pilote de ce processus.");
            }
            clore(ancien, aujourdhui, MotifFin.REMPLACEMENT);
        });
        depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(structureId, personne.id())
                .ifPresent(copilote -> clore(copilote, aujourdhui, MotifFin.REMPLACEMENT));

        HabilitationProcessus nommee = enregistrer(nouvelle(personne, leProcessus, RoleSurLeProcessus.PILOTE));
        journal.creation(objet(nommee));
        prevenir(nommee);
        piloteChange(nommee.getDirectionId(), nommee.getStructureId(), nommee.getUtilisateurId());
        return HabilitationDto.de(nommee);
    }

    /** Clôt une habilitation en cours, avec son motif. Le remplacement d'un pilote a son propre geste. */
    @Transactional
    public HabilitationDto clore(UUID id, ClotureSaisie saisie) {
        if (saisie == null || saisie.motif() == null) {
            throw refus("Le motif de la clôture est obligatoire.");
        }
        if (saisie.motif() == MotifFin.REMPLACEMENT) {
            throw refus("Pour remplacer le pilote, utilisez le remplacement : il nomme le nouveau dans le même geste.");
        }
        UUID directionId = DirectionCourante.exiger();
        HabilitationProcessus habilitation = depot.findById(id)
                .filter(h -> directionId.equals(h.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucune habilitation ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
        if (!habilitation.enCours()) {
            throw conflit("Cette habilitation est déjà close depuis le " + habilitation.getDateFin() + ".");
        }
        clore(habilitation, LocalDate.now(), saisie.motif());
        if (habilitation.getRole() == RoleSurLeProcessus.PILOTE) {
            piloteChange(habilitation.getDirectionId(), habilitation.getStructureId(), null);
        }
        return HabilitationDto.de(habilitation);
    }

    // ------------------------------------------------------------------ règles

    private void clore(HabilitationProcessus habilitation, LocalDate le, MotifFin motif) {
        habilitation.clore(le, motif);
        // Écrite tout de suite : la nomination qui suit ne passerait pas l'index « un pilote en cours ».
        depot.saveAndFlush(habilitation);
        journal.action(objet(habilitation), ActionJournal.DESACTIVATION, "motif", null, motif.name());
    }

    /** Les résultats en attente de décision suivront le pilote, une fois la transaction validée. */
    private void piloteChange(UUID directionId, UUID processusId, String piloteId) {
        evenements.publishEvent(new PiloteChange(directionId, processusId, piloteId));
    }

    private HabilitationProcessus enregistrer(HabilitationProcessus habilitation) {
        try {
            return depot.saveAndFlush(habilitation);
        } catch (DataIntegrityViolationException e) {
            throw conflit("Les habilitations de ce processus viennent d'être modifiées par ailleurs. Rechargez la liste et recommencez.");
        }
    }

    private static HabilitationProcessus nouvelle(PersonnesDeLaDirection.Personne personne, StructureDto leProcessus, RoleSurLeProcessus role) {
        return HabilitationProcessus.builder()
                .utilisateurId(personne.id())
                .utilisateurNom(personne.nom())
                .utilisateurEmail(personne.email())
                .structureId(leProcessus.getId())
                .structureLibelle(leProcessus.getLibelleLong())
                .role(role)
                .dateDebut(LocalDate.now())
                .build();
    }

    /** Le processus, s'il est une structure SERVICE de la direction de l'appelant. */
    private StructureDto processusDeMaDirection(UUID structureId) {
        StructureDto leProcessus = processus.processusANommer(structureId);
        if (!Objects.equals(processus.directionDe(leProcessus), processus.maDirection())) {
            throw new BusinessException("Aucun processus ne porte cet identifiant : " + structureId, HttpStatus.NOT_FOUND);
        }
        return leProcessus;
    }

    /** La cloche de la personne nommée : elle part avec la transaction, ou pas du tout. */
    private void prevenir(HabilitationProcessus h) {
        cloche.sonner(h.getUtilisateurId(), "PILOTAGE_HABILITATION:" + h.getId(), "PILOTAGE_HABILITATION",
                "Vous êtes " + libelle(h.getRole()) + " du processus " + h.getStructureLibelle(),
                "Vous pouvez désormais ouvrir son tableau de bord dans l'espace de pilotage.",
                h.getStructureId(), h.getStructureId().toString(), "PROCESSUS");
    }

    private static Journal.Objet objet(HabilitationProcessus h) {
        return new Journal.Objet(TYPE_JOURNAL, h.getId(), h.getRole().name(), h.getStructureId(), h.getDirectionId());
    }

    private static String libelle(RoleSurLeProcessus role) {
        return role == RoleSurLeProcessus.PILOTE ? "pilote" : "copilote";
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }

    private static BusinessException conflit(String message) {
        return new BusinessException(message, HttpStatus.CONFLICT);
    }
}
