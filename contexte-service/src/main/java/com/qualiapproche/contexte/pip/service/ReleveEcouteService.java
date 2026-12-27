package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.ReleveEcouteDto;
import com.qualiapproche.contexte.pip.dto.ReleveEcouteSaisie;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.entities.ReleveEcoute;
import com.qualiapproche.contexte.pip.enumeration.StatutReleveEcoute;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.repository.ReleveEcouteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ReleveEcouteService {

    private final ReleveEcouteRepository repo;
    private final PartieInteresseeRepository piRepo;
    private final NumerotationPI numerotation;

    public ReleveEcouteService(ReleveEcouteRepository repo,
                               PartieInteresseeRepository piRepo,
                               NumerotationPI numerotation) {
        this.repo = repo;
        this.piRepo = piRepo;
        this.numerotation = numerotation;
    }

    @Transactional(readOnly = true)
    public Page<ReleveEcouteDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return repo.findByDirectionId(dir, pageable).map(ReleveEcouteDto::de);
    }

    @Transactional(readOnly = true)
    public Page<ReleveEcouteDto> listerParPI(UUID partieInteresseeId, Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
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
        PartieInteressee pi = piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        ReleveEcoute releve = ReleveEcoute.builder()
                .reference(numerotation.prochainReleve(dir))
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .dateReleve(saisie.dateReleve())
                .typeInteraction(saisie.typeInteraction())
                .canal(saisie.canal())
                .animateurId(saisie.animateurId())
                .participantsIds(saisie.participantsIds())
                .participantsNoms(saisie.participantsNoms())
                .synthese(saisie.synthese())
                .satisfactionPercue(saisie.satisfactionPercue())
                .signaux(saisie.signaux())
                .suites(saisie.suites())
                .statut(StatutReleveEcoute.BROUILLON)
                .build();
        return ReleveEcouteDto.de(repo.save(releve));
    }

    @Transactional
    public ReleveEcouteDto valider(UUID id) {
        UUID dir = DirectionCourante.exiger();
        ReleveEcoute releve = trouver(id, dir);
        if (releve.getStatut() != StatutReleveEcoute.BROUILLON) {
            throw new BusinessException("Seul un brouillon peut être validé", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        releve.valider();
        return ReleveEcouteDto.de(repo.save(releve));
    }

    @Transactional
    public ReleveEcouteDto archiver(UUID id) {
        UUID dir = DirectionCourante.exiger();
        ReleveEcoute releve = trouver(id, dir);
        if (releve.getStatut() == StatutReleveEcoute.ARCHIVE) {
            return ReleveEcouteDto.de(releve);
        }
        releve.archiver();
        return ReleveEcouteDto.de(repo.save(releve));
    }

    private ReleveEcoute trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Relevé d'écoute introuvable", HttpStatus.NOT_FOUND));
    }
}
