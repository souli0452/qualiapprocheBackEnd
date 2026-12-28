package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.contexte.dto.ReleveEcouteDto;
import com.qualiapproche.contexte.dto.ReleveEcouteSaisie;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.entities.ReleveEcoute;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.StatutReleveEcoute;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.ReleveEcouteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Les relevés des échanges avec les parties intéressées. */
@Service
@RequiredArgsConstructor
public class ReleveEcouteService {

    private final ReleveEcouteRepository repo;
    private final AccesAuxPartiesInteressees acces;
    private final Organisme organisme;
    private final Journal journal;
    private final Numerotation numerotation;

    @Transactional(readOnly = true)
    public Page<ReleveEcouteDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return repo.findAll(Filtres.tous(Filtres.deLaDirection(dir), acces.desFichesVisibles()), pageable).map(ReleveEcouteDto::de);
    }

    @Transactional(readOnly = true)
    public Page<ReleveEcouteDto> listerParPI(UUID partieInteresseeId, Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        acces.exiger(partieInteresseeId);
        return repo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, dir, pageable)
                .map(ReleveEcouteDto::de);
    }

    @Transactional(readOnly = true)
    public ReleveEcouteDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return ReleveEcouteDto.de(trouver(id, dir));
    }

    @Transactional
    public ReleveEcouteDto creer(ReleveEcouteSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = acces.exiger(saisie.partieInteresseeId());
        ReleveEcoute releve = ReleveEcoute.builder()
                .reference(numerotation.releveEcoute(dir))
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .dateReleve(saisie.dateReleve())
                .typeInteraction(saisie.typeInteraction())
                .canal(saisie.canal())
                .animateurId(organisme.personneRetenue(saisie.animateurId(), null))
                .participantsIds(saisie.participantsIds())
                .participantsNoms(saisie.participantsNoms())
                .synthese(saisie.synthese())
                .satisfactionPercue(saisie.satisfactionPercue())
                .signaux(saisie.signaux())
                .suites(saisie.suites())
                .statut(StatutReleveEcoute.BROUILLON)
                .build();
        ReleveEcoute cree = repo.save(releve);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.RELEVE, "releve", null,
                cree.getReference() + " — " + cree.getSynthese());
        return ReleveEcouteDto.de(cree);
    }

    @Transactional
    public ReleveEcouteDto valider(UUID id) {
        UUID dir = DirectionCourante.exiger();
        ReleveEcoute releve = trouver(id, dir);
        if (releve.getStatut() != StatutReleveEcoute.BROUILLON) {
            throw new BusinessException("Seul un brouillon peut être validé", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        StatutReleveEcoute avant = releve.getStatut();
        releve.valider();
        return enregistrer(releve, avant);
    }

    @Transactional
    public ReleveEcouteDto archiver(UUID id) {
        UUID dir = DirectionCourante.exiger();
        ReleveEcoute releve = trouver(id, dir);
        if (releve.getStatut() == StatutReleveEcoute.ARCHIVE) {
            return ReleveEcouteDto.de(releve);
        }
        StatutReleveEcoute avant = releve.getStatut();
        releve.archiver();
        return enregistrer(releve, avant);
    }

    private ReleveEcouteDto enregistrer(ReleveEcoute releve, StatutReleveEcoute avant) {
        ReleveEcoute enregistre = repo.save(releve);
        journal.action(acces.objetDe(enregistre.getPartieInteresseeId()), ActionJournal.RELEVE, "releve", avant.libelle(),
                enregistre.getReference() + " — " + enregistre.getStatut().libelle());
        return ReleveEcouteDto.de(enregistre);
    }

    private ReleveEcoute trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(r -> directionId.equals(r.getDirectionId())).filter(r -> acces.voit(r.getPartieInteresseeId()))
                .orElseThrow(() -> new BusinessException("Relevé d'écoute introuvable", HttpStatus.NOT_FOUND));
    }
}
