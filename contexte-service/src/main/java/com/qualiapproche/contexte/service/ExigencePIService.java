package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.ExigencePIModifiee;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.dto.ExigenceCreationSaisie;
import com.qualiapproche.contexte.dto.ExigenceModificationSaisie;
import com.qualiapproche.contexte.dto.ExigencePIDto;
import com.qualiapproche.contexte.dto.ExigencePIResumeDto;
import com.qualiapproche.contexte.dto.ExigenceStatutSaisie;
import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.StatutExigence;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.ExigencePIRepository;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/** Les exigences des parties intéressées, et qui peut statuer sur chacune. */
@Service
@RequiredArgsConstructor
public class ExigencePIService {

    private static final int MOTIF_MAX = 500;

    private final ExigencePIRepository exiRepo;
    private final AccesAuxPartiesInteressees acces;
    private final Numerotation numerotation;
    private final Journal journal;
    private final Organisme organisme;
    private final PermissionChecker perm;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public Page<ExigencePIResumeDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return exiRepo.findAll(Filtres.tous(Filtres.deLaDirection(dir), visibles()), pageable).map(ExigencePIResumeDto::de);
    }

    @Transactional(readOnly = true)
    public ExigencePIDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return ExigencePIDto.de(trouver(id, dir));
    }

    @Transactional
    public ExigencePIDto creer(ExigenceCreationSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = acces.exiger(saisie.partieInteresseeId());
        if (pi.isArchive()) {
            throw Saisie.conflit("Cette partie intéressée est archivée : elle ne reçoit plus d'exigence.");
        }
        String ref = numerotation.exigence(dir);
        ExigencePI exi = ExigencePI.builder()
                .reference(ref)
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .libelle(saisie.libelle())
                .description(saisie.description())
                .type(saisie.type())
                .domaine(saisie.domaine())
                .referenceTexte(saisie.referenceTexte())
                .responsableExigenceId(organisme.personneRetenue(saisie.responsableExigenceId(), pi.getResponsableId()))
                .statut(StatutExigence.A_ANALYSER)
                .dateEcheance(saisie.dateEcheance())
                .priorite(saisie.priorite())
                .arbitrageDirectionRequis(saisie.type().imperativeArbitrage())
                .pertinente(true)
                .lieClimat(false)
                .observations(saisie.observations())
                .build();
        ExigencePI saved = exiRepo.save(exi);
        journal.action(objet(saved), ActionJournal.CREATION, "statut", null, saved.getStatut());
        eventPublisher.publishEvent(new ExigencePIModifiee(
                saved.getId(), pi.getId(), dir, saved.getReference(), saved.getStatut().name()));
        return ExigencePIDto.de(saved);
    }

    @Transactional
    public ExigencePIDto modifier(UUID id, ExigenceModificationSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ExigencePI exi = trouver(id, dir);
        if (!exi.peutEtreModifiee()) {
            throw new BusinessException("L'exigence ne peut plus être modifiée dans son statut actuel", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        Map<String, Object> avant = exi.releve();
        exi.setLibelle(saisie.libelle());
        exi.setDescription(saisie.description());
        exi.setDateEcheance(saisie.dateEcheance());
        exi.setObservations(saisie.observations());
        if (saisie.priorite() != null) {
            exi.setPriorite(saisie.priorite());
        }
        exi.setResponsableExigenceId(organisme.personneRetenue(saisie.responsableExigenceId(), exi.getResponsableExigenceId()));
        ExigencePI saved = exiRepo.save(exi);
        journal.modifications(objet(saved), avant, saved.releve());
        eventPublisher.publishEvent(new ExigencePIModifiee(
                saved.getId(), saved.getPartieInteresseeId(), dir, saved.getReference(), saved.getStatut().name()));
        return ExigencePIDto.de(saved);
    }

    @Transactional
    public ExigencePIDto changerStatut(UUID id, ExigenceStatutSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ExigencePI exi = trouver(id, dir);
        StatutExigence ancienStatut = exi.getStatut();
        if (!ancienStatut.peutDevenir(saisie.statut())) {
            throw Saisie.conflit("Une exigence « " + ancienStatut.libelle() + " » ne peut pas devenir « "
                    + saisie.statut().libelle() + " ».");
        }
        exigerLaCompetence(exi, saisie);
        if (saisie.statut() == StatutExigence.OBSOLETE) {
            // Un motif est requis pour déclarer une exigence obsolète
            if (saisie.motif() == null || saisie.motif().isBlank()) {
                throw new BusinessException("Un motif est requis pour déclarer une exigence obsolète",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            exi.setMotifObsolescence(Saisie.borne(saisie.motif(), MOTIF_MAX, "Le motif d'obsolescence"));
        }
        exi.setMotifNonTraitement(saisie.statut() == StatutExigence.NON_TRAITEE ? Saisie.texte(saisie.motif()) : null);
        exi.setMotifNonPertinence(saisie.statut() == StatutExigence.NON_PERTINENTE
                ? Saisie.borne(saisie.motif(), MOTIF_MAX, "Le motif de non-pertinence") : null);
        exi.setPertinente(saisie.statut() != StatutExigence.NON_PERTINENTE);
        exi.setStatut(saisie.statut());
        ExigencePI saved = exiRepo.save(exi);
        journal.action(objet(saved), ActionJournal.DECISION, "statut", ancienStatut,
                Saisie.texte(saisie.motif()) == null ? saisie.statut() : saisie.statut() + " — " + saisie.motif().strip());
        eventPublisher.publishEvent(new ExigencePIModifiee(
                saved.getId(), saved.getPartieInteresseeId(), dir, saved.getReference(), saved.getStatut().name()));
        return ExigencePIDto.de(saved);
    }

    /**
     * Renoncer à une exigence légale, réglementaire ou contractuelle engage l'organisme : la direction
     * seule en décide, et dit pourquoi. Toute autre décision revient à qui valide.
     */
    private void exigerLaCompetence(ExigencePI exi, ExigenceStatutSaisie saisie) {
        boolean arbitrage = exi.isArbitrageDirectionRequis() && saisie.statut().ecartee();
        if (arbitrage && !perm.detient(PermissionsPartiesInteressees.ARBITRAGE)) {
            throw new BusinessException("Écarter une exigence légale, réglementaire ou contractuelle demande"
                    + " l'arbitrage de la direction.", HttpStatus.FORBIDDEN);
        }
        if (arbitrage && Saisie.texte(saisie.motif()) == null) {
            throw Saisie.refus("L'arbitrage de la direction doit être motivé.");
        }
        if (!arbitrage && !perm.detient(PermissionsPartiesInteressees.VALIDATION)) {
            throw new BusinessException("Statuer sur cette exigence demande la validation des parties intéressées.",
                    HttpStatus.FORBIDDEN);
        }
    }

    /** Une exigence se montre à qui voit sa partie intéressée, et à qui elle est confiée. */
    private boolean visible(ExigencePI exi) {
        UUID responsable = exi.getResponsableExigenceId();
        return acces.voit(exi.getPartieInteresseeId())
                || responsable != null && AccesAuxPartiesInteressees.estLui(responsable.toString());
    }

    private Specification<ExigencePI> visibles() {
        Specification<ExigencePI> desFiches = acces.desFichesVisibles();
        String moi = SecurityUtils.getCurrentUserId();
        return desFiches == null || moi == null ? desFiches : desFiches.or((exigence, requete, cb) ->
                cb.equal(exigence.get("responsableExigenceId").as(String.class), moi));
    }

    /** L'exigence de cette partie intéressée : ce qui la traite ne se rattache pas à celle d'une autre. */
    ExigencePI exigerDe(UUID id, UUID partieInteresseeId) {
        ExigencePI exi = trouver(id, DirectionCourante.exiger());
        if (!partieInteresseeId.equals(exi.getPartieInteresseeId())) {
            throw Saisie.refus("L'exigence " + exi.getReference() + " n'est pas celle de cette partie intéressée.");
        }
        return exi;
    }

    private static Journal.Objet objet(ExigencePI exi) {
        return new Journal.Objet("EXI", exi.getId(), exi.getReference(), exi.getDirectionId());
    }

    private ExigencePI trouver(UUID id, UUID directionId) {
        return exiRepo.findById(id)
                .filter(e -> directionId.equals(e.getDirectionId())).filter(this::visible)
                .orElseThrow(() -> new BusinessException("Exigence introuvable", HttpStatus.NOT_FOUND));
    }
}
