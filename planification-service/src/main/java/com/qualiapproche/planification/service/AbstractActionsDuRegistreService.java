package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.plan.AbstractActionDeTraitement;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.dto.ActionDuRegistreDto;
import com.qualiapproche.planification.dto.ActionDuRegistreSaisie;
import com.qualiapproche.planification.dto.PieceDto;
import com.qualiapproche.planification.dto.ValeurDto;
import com.qualiapproche.planification.entities.ActionDuRegistre;
import com.qualiapproche.planification.entities.PieceDAction;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.repository.ActionDuRegistreRepository;
import com.qualiapproche.planification.repository.ActionDuRegistreSpecification;
import com.qualiapproche.planification.utils.PermissionsRisques;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Les actions d'un risque ou d'une opportunité, de la proposition à la solde.
 *
 * <p>Les deux familles suivent les mêmes règles ; chacune ne dit que d'où vient son dossier et à qui
 * rendre son avancement. Proposées pendant l'analyse, les actions sont engagées ensemble à la
 * validation du traitement ({@link EngagementDesActions}) ; ajoutées ensuite, elles le sont aussitôt.</p>
 */
@Slf4j
@RequiredArgsConstructor
public abstract class AbstractActionsDuRegistreService<A extends ActionDuRegistre> {

    private static final int INTITULE_MAX = 200;
    private static final int TEXTE_MAX = 2000;

    private final ActionDuRegistreRepository<A> depot;
    private final OutilsDesActions outils;

    /** Une action neuve, rattachée à ce dossier. */
    protected abstract A nouvelle(UUID dossierId);

    protected abstract List<A> actionsDe(UUID dossierId);

    /** Le dossier, s'il relève de la direction de l'appelant ; 404 sinon. */
    abstract DossierATraiter lisible(UUID dossierId);

    /** Le dossier, tenu jusqu'à la fin de la transaction. */
    abstract Optional<DossierATraiter> verrouille(UUID dossierId);

    /** Rend à la fiche le compte de ses actions, d'où elle tire ses faits. */
    abstract void rendreCompte(UUID dossierId, int total, int soldees);

    @Transactional(readOnly = true)
    public List<ActionDuRegistreDto> lister(UUID dossierId) {
        DossierATraiter dossier = lisible(dossierId);
        return presenter(actionsDe(dossierId), a -> dossier);
    }

    /** Les actions confiées à l'appelant, soldées comprises, par échéance. */
    @Transactional(readOnly = true)
    public Page<ActionDuRegistreDto> miennes(Pageable pageable) {
        UUID moi;
        try {
            moi = UUID.fromString(String.valueOf(SecurityUtils.getCurrentUserId()));
        } catch (IllegalArgumentException e) {
            return Page.empty(pageable);
        }
        Page<A> page = depot.findAll(
                ActionDuRegistreSpecification.miennes(DirectionCourante.exiger(), moi),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.ASC, "dateEcheance"), CHAMPS_TRIABLES));
        return new PageImpl<>(presenter(page.getContent(), a -> lisible(a.getDossierId())),
                page.getPageable(), page.getTotalElements());
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur l'échéance ascendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("numero", "intitule", "statut",
            "dateEcheance", "dateRealisation", "engageeLe");

    @Transactional
    public ActionDuRegistreDto ajouter(UUID dossierId, ActionDuRegistreSaisie saisie) {
        DossierATraiter dossier = lisible(dossierId);
        exigerDePlanifier(dossier);
        A action = nouvelle(dossierId);
        action.setDirectionId(dossier.directionId());
        action.setStatut(StatutAction.BROUILLON);
        recopier(saisie, action, dossier);
        A ajoutee = depot.saveAndFlush(action);
        outils.journal().action(dossier.objet(), ActionJournal.CREATION, "action", null, ajoutee.getIntitule());
        return engagerEtCompter(ajoutee, dossier);
    }

    /** Une proposition se corrige ; engagée, l'action ne se réécrit plus. */
    @Transactional
    public ActionDuRegistreDto modifier(UUID id, ActionDuRegistreSaisie saisie) {
        A action = exiger(id);
        DossierATraiter dossier = lisible(action.getDossierId());
        exigerDePlanifier(dossier);
        exigerProposition(action);
        recopier(saisie, action, dossier);
        A modifiee = depot.saveAndFlush(action);
        outils.journal().action(dossier.objet(), ActionJournal.MODIFICATION, "action", null, modifiee.getIntitule());
        return engagerEtCompter(modifiee, dossier);
    }

    /** Admis même si le dossier n'accepte plus d'action : une proposition oubliée en bloquerait la clôture. */
    @Transactional
    public void supprimer(UUID id) {
        A action = exiger(id);
        DossierATraiter dossier = lisible(action.getDossierId());
        exigerDeTraiter();
        exigerProposition(action);
        outils.journal().action(dossier.objet(), ActionJournal.DESACTIVATION, "action", action.getIntitule(), null);
        outils.pieces().supprimer(outils.pieces().de(id));
        depot.delete(action);
        depot.flush();
        compter(dossier.id());
    }

    /** Abandonne une action engagée, avec son motif : elle ne compte plus dans l'avancement du plan. */
    @Transactional
    public ActionDuRegistreDto annuler(UUID id, String motif) {
        A action = exiger(id);
        exigerDeTraiter();
        DossierATraiter dossier = verrouille(action.getDossierId()).orElseThrow(() -> introuvable(id));
        if (!action.getStatut().enCours()) {
            throw conflit("Seule une action en cours s'annule : celle-ci est « " + action.getStatut().libelle() + " ».");
        }
        action.setMotifAnnulation(obligatoire(motif, TEXTE_MAX, "Le motif d'annulation"));
        StatutAction avant = action.getStatut();
        action.setStatut(StatutAction.ANNULEE);
        A annulee = depot.saveAndFlush(action);
        outils.journal().action(dossier.objet(), ActionJournal.DESACTIVATION, "action." + annulee.getNumero(), avant,
                StatutAction.ANNULEE + " — " + annulee.getMotifAnnulation());
        outils.circuit().oublier(id);
        compter(dossier.id());
        return presenter(annulee, dossier);
    }

    /** Confie l'action à quelqu'un d'autre tant qu'elle reste à réaliser ; déclinée, elle se réattribue dans son circuit. */
    @Transactional
    public ActionDuRegistreDto confier(UUID id, UUID responsableId) {
        A action = exiger(id);
        DossierATraiter dossier = lisible(action.getDossierId());
        exigerDeTraiter();
        if (action.getStatut() != StatutAction.A_REALISER) {
            throw conflit(action.getStatut() == StatutAction.A_REAFFECTER
                    ? "Cette action a été déclinée : désignez son nouveau responsable dans le circuit."
                    : "Le responsable d'une action « " + action.getStatut().libelle() + " » ne se change pas ici.");
        }
        if (responsableId == null) {
            throw refus("Désignez le nouveau responsable de l'action.");
        }
        if (!responsableId.equals(action.getResponsableId())) {
            String ancien = action.getResponsableNom();
            action.setResponsableNom(outils.personnes().exiger(responsableId.toString(), dossier.directionId()).nom());
            action.setResponsableId(responsableId);
            depot.save(action);
            outils.journal().action(dossier.objet(), ActionJournal.MODIFICATION, "action." + action.getNumero() + ".responsable",
                    ancien, action.getResponsableNom());
            outils.circuit().changerDeResponsable(action, dossier);
        }
        return presenter(action, dossier);
    }

    @Transactional
    public PieceDto joindre(UUID id, MultipartFile fichier) {
        A action = exiger(id);
        exigerDeDocumenter(action);
        return PieceDto.de(outils.pieces().deposer(fichier, id, lisible(action.getDossierId()).reference()));
    }

    @Transactional
    public void retirer(UUID id, UUID pieceId) {
        A action = exiger(id);
        exigerDeDocumenter(action);
        outils.pieces().supprimer(List.of(outils.pieces().exiger(id, pieceId)));
    }

    @Transactional(readOnly = true)
    public PieceDAction piece(UUID id, UUID pieceId) {
        exiger(id);
        return outils.pieces().exiger(id, pieceId);
    }

    /**
     * Applique une décision du circuit de l'action. Le dossier est verrouillé d'abord : deux dernières
     * actions soldées en même temps ne verraient sinon ni l'une ni l'autre que le plan est terminé.
     */
    @Transactional
    public void surDecision(UUID id, String etat, String decision, String commentaire, Map<String, Object> champs) {
        A action = depot.findById(id).orElse(null);
        DossierATraiter dossier = action == null ? null : verrouille(action.getDossierId()).orElse(null);
        if (dossier == null) {
            log.warn("Rappel du circuit pour une action inconnue : {}.", id);
            return;
        }
        String code = decision == null ? "" : decision.strip().toUpperCase(Locale.ROOT);
        StatutAction avant = action.getStatut();
        if (!action.suivre(code, etat, texte(champs, AbstractActionDeTraitement.CHAMP_CONSTAT), LocalDate.now())) {
            log.warn("Action {} (« {} ») : état « {} » (décision {}) sans effet.", action.getNumero(), avant, etat, code);
            return;
        }
        if (AbstractActionDeTraitement.REAFFECTER.equals(code)) {
            inscrireLeResponsable(action, dossier, texte(champs, AbstractActionDeTraitement.CHAMP_RESPONSABLE));
        }
        A suivie = depot.saveAndFlush(action);
        outils.journal().action(dossier.objet(), ActionJournal.VALIDATION, "action." + suivie.getNumero(), avant,
                commentaire == null || commentaire.isBlank() ? suivie.getStatut() : suivie.getStatut() + " — " + commentaire.strip());
        compter(dossier.id());
    }

    private void inscrireLeResponsable(A action, DossierATraiter dossier, String designe) {
        if (designe == null || action.estConfieeA(designe)) {
            return;
        }
        String ancien = action.getResponsableNom();
        try {
            action.setResponsableId(UUID.fromString(designe));
        } catch (IllegalArgumentException e) {
            log.error("Action {} : le responsable désigné « {} » n'est pas un identifiant.", action.getNumero(), designe);
            return;
        }
        action.setResponsableNom(outils.personnes().nomOuRien(designe));
        outils.journal().action(dossier.objet(), ActionJournal.MODIFICATION, "action." + action.getNumero() + ".responsable",
                ancien, action.getResponsableNom());
        outils.circuit().decrire(action, dossier);
    }

    private ActionDuRegistreDto engagerEtCompter(A action, DossierATraiter dossier) {
        if (dossier.executoire()) {
            outils.engagement().engagerSiPossible(action, dossier, depot);
        }
        compter(dossier.id());
        return presenter(action, dossier);
    }

    /** Une action annulée ne compte plus ; une proposition compte, non soldée. */
    private void compter(UUID dossierId) {
        List<A> retenues = actionsDe(dossierId).stream().filter(a -> a.getStatut() != StatutAction.ANNULEE).toList();
        rendreCompte(dossierId, retenues.size(), (int) retenues.stream().filter(a -> a.getStatut() == StatutAction.SOLDEE).count());
    }

    private void recopier(ActionDuRegistreSaisie s, A a, DossierATraiter dossier) {
        a.setIntitule(obligatoire(s.intitule(), INTITULE_MAX, "L'intitulé de l'action"));
        a.setDescription(borne(s.description(), TEXTE_MAX, "La description"));
        a.setCritereEfficacite(obligatoire(s.critereEfficacite(), TEXTE_MAX, "Le critère d'efficacité, sur lequel l'action sera jugée,"));
        if (s.dateEcheance() == null) {
            throw refus("L'échéance de l'action est obligatoire.");
        }
        a.setDateEcheance(s.dateEcheance());
        if (s.processusId() == null || s.processusId().equals(dossier.processusId())) {
            a.setProcessusId(dossier.processusId());
            a.setProcessusLibelle(dossier.processusLibelle());
        } else if (!s.processusId().equals(a.getProcessusId())) {
            StructureDto structure = outils.processus().processusANommer(s.processusId());
            if (!dossier.directionId().equals(outils.processus().directionDe(structure))) {
                throw refus("Ce processus n'appartient pas à votre direction.");
            }
            a.setProcessusId(s.processusId());
            a.setProcessusLibelle(structure.getLibelleLong());
        }
        if (!Objects.equals(s.responsableId(), a.getResponsableId())) {
            a.setResponsableNom(s.responsableId() == null ? null
                    : outils.personnes().exiger(s.responsableId().toString(), dossier.directionId()).nom());
            a.setResponsableId(s.responsableId());
        }
    }

    private A exiger(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id).filter(a -> directionId.equals(a.getDirectionId())).orElseThrow(() -> introuvable(id));
    }

    private void exigerDePlanifier(DossierATraiter dossier) {
        exigerDeTraiter();
        if (dossier.refus() != null) {
            throw conflit(dossier.refus());
        }
    }

    private void exigerDeTraiter() {
        if (!traite()) {
            throw new BusinessException("Constituer ce plan d'action demande la permission « " + PermissionsRisques.TRAITEMENT + " ».",
                    HttpStatus.FORBIDDEN);
        }
    }

    private boolean traite() {
        return outils.perm().detient(PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION);
    }

    /** Une action terminée garde ses pièces : elles appuient les décisions déjà prises. */
    private void exigerDeDocumenter(A action) {
        if (!action.estConfieeA(SecurityUtils.getCurrentUserId()) && !traite()) {
            throw new BusinessException("Seuls le responsable de l'action et ceux qui traitent le dossier y joignent des pièces.",
                    HttpStatus.FORBIDDEN);
        }
        if (action.getStatut().terminee()) {
            throw conflit("Cette action est « " + action.getStatut().libelle() + " » : ses pièces ne changent plus.");
        }
    }

    private void exigerProposition(A action) {
        if (action.getStatut() != StatutAction.BROUILLON) {
            throw conflit("L'action " + action.getNumero() + " est engagée : elle s'annule, elle ne se réécrit pas.");
        }
    }

    private ActionDuRegistreDto presenter(A action, DossierATraiter dossier) {
        return presenter(List.of(action), a -> dossier).get(0);
    }

    private List<ActionDuRegistreDto> presenter(List<A> actions, Function<A, DossierATraiter> source) {
        Map<UUID, List<PieceDto>> pieces = outils.pieces().parAction(actions.stream().map(ActionDuRegistre::getId).toList());
        LocalDate jour = LocalDate.now();
        return actions.stream().map(a -> {
            DossierATraiter d = source.apply(a);
            return new ActionDuRegistreDto(a.getId(), a.getNumero(), d.type(), d.id(), d.reference(), d.intitule(), a.getIntitule(),
                    a.getDescription(), a.getProcessusId(), a.getProcessusLibelle(), a.getResponsableId(), a.getResponsableNom(),
                    a.getDateEcheance(), a.getDateRealisation(), a.getCritereEfficacite(), a.getConstatEfficacite(),
                    new ValeurDto(a.getStatut().name(), a.getStatut().libelle()), a.enRetard(jour), a.getMotifAnnulation(),
                    pieces.getOrDefault(a.getId(), List.of()));
        }).toList();
    }

    private static String texte(Map<String, Object> champs, String nom) {
        Object valeur = champs == null ? null : champs.get(nom);
        return valeur == null || valeur.toString().isBlank() ? null : valeur.toString().strip();
    }

    private static String obligatoire(String valeur, int max, String champ) {
        String retenue = borne(valeur, max, champ);
        if (retenue == null) {
            throw refus(champ + " est obligatoire.");
        }
        return retenue;
    }

    private static String borne(String valeur, int max, String champ) {
        String retenue = valeur == null || valeur.isBlank() ? null : valeur.strip();
        if (retenue != null && retenue.length() > max) {
            throw refus(champ + " dépasse " + max + " caractères.");
        }
        return retenue;
    }

    private static BusinessException introuvable(UUID id) {
        return new BusinessException("Aucune action ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND);
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }

    private static BusinessException conflit(String message) {
        return new BusinessException(message, HttpStatus.CONFLICT);
    }
}
