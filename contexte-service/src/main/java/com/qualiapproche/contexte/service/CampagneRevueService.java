package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.dto.CampagneRevueDto;
import com.qualiapproche.contexte.dto.CampagneRevueSaisie;
import com.qualiapproche.contexte.entities.CampagneRevue;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.StatutCampagneRevue;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.CampagneRevueRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Les campagnes de revue ; la clôture d'une revue fait avancer celle qui est en cours. */
@Service
@RequiredArgsConstructor
public class CampagneRevueService {

    private final CampagneRevueRepository repo;
    private final Numerotation numerotation;
    private final AccesAuxPartiesInteressees acces;
    private final Organisme organisme;
    private final Journal journal;

    @Transactional(readOnly = true)
    public List<CampagneRevueDto> lister() {
        UUID dir = DirectionCourante.exiger();
        return repo.findByDirectionIdOrderByAnneeDescCycleDesc(dir).stream()
                .map(CampagneRevueDto::de).toList();
    }

    @Transactional(readOnly = true)
    public CampagneRevueDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return CampagneRevueDto.de(trouver(id, dir));
    }

    @Transactional
    public CampagneRevueDto creer(CampagneRevueSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        if (repo.findByDirectionIdAndAnneeAndCycle(dir, saisie.annee(), saisie.cycle()).isPresent()) {
            throw new BusinessException("Une campagne existe déjà pour ce cycle", HttpStatus.CONFLICT);
        }
        List<String> parties = parties(saisie.partiesIds());
        CampagneRevue campagne = CampagneRevue.builder()
                .reference(numerotation.campagneDeRevue(dir))
                .annee(saisie.annee())
                .cycle(saisie.cycle())
                .dateDebut(saisie.dateDebut())
                .dateFin(saisie.dateFin())
                .responsableId(organisme.personneRetenue(saisie.responsableId(), null))
                .partiesIds(String.join(",", parties))
                .totalParties(parties.size())
                .partiesRevues(0)
                .statut(StatutCampagneRevue.EN_PREPARATION)
                .observations(saisie.observations())
                .build();
        CampagneRevue creee = repo.save(campagne);
        journal.action(objet(creee), ActionJournal.CREATION, "statut", null, creee.getStatut());
        return CampagneRevueDto.de(creee);
    }

    @Transactional
    public CampagneRevueDto demarrer(UUID id) {
        UUID dir = DirectionCourante.exiger();
        CampagneRevue c = trouver(id, dir);
        if (c.getStatut() != StatutCampagneRevue.EN_PREPARATION) {
            throw new BusinessException("La campagne ne peut être démarrée que depuis l'état EN_PREPARATION", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        c.demarrer();
        return enregistrer(c, StatutCampagneRevue.EN_PREPARATION);
    }

    @Transactional
    public CampagneRevueDto cloturer(UUID id) {
        UUID dir = DirectionCourante.exiger();
        CampagneRevue c = trouver(id, dir);
        if (c.getStatut() == StatutCampagneRevue.TERMINEE || c.getStatut() == StatutCampagneRevue.ANNULEE) {
            return CampagneRevueDto.de(c);
        }
        StatutCampagneRevue avant = c.getStatut();
        c.setStatut(StatutCampagneRevue.TERMINEE);
        c.setDateClotureEffective(LocalDate.now());
        return enregistrer(c, avant);
    }

    private CampagneRevueDto enregistrer(CampagneRevue campagne, StatutCampagneRevue avant) {
        CampagneRevue enregistree = repo.save(campagne);
        journal.action(objet(enregistree), ActionJournal.MODIFICATION, "statut", avant, enregistree.getStatut());
        return CampagneRevueDto.de(enregistree);
    }

    /** Les fiches à revoir, chacune une fois et toutes du registre : un identifiant perdu empêcherait la campagne de finir. */
    private List<String> parties(String saisies) {
        if (Saisie.texte(saisies) == null) {
            return List.of();
        }
        return Arrays.stream(saisies.split(",")).map(String::strip).filter(id -> !id.isEmpty()).distinct()
                .map(id -> acces.exiger(identifiant(id)).getId().toString()).toList();
    }

    private static UUID identifiant(String saisi) {
        try {
            return UUID.fromString(saisi);
        } catch (IllegalArgumentException e) {
            throw Saisie.refus("Cet identifiant de partie intéressée n'est pas valide : " + saisi);
        }
    }

    private static Journal.Objet objet(CampagneRevue c) {
        return new Journal.Objet("CAMPAGNE_PI", c.getId(), c.getReference(), c.getDirectionId());
    }

    private CampagneRevue trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(c -> directionId.equals(c.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Campagne de revue introuvable", HttpStatus.NOT_FOUND));
    }
}
