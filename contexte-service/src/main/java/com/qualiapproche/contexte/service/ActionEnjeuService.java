package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.plan.AbstractActionDeTraitement;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.dto.ActionEnjeuDto;
import com.qualiapproche.contexte.dto.ActionSaisie;
import com.qualiapproche.contexte.dto.FiltreActions;
import com.qualiapproche.contexte.dto.PreuveDto;
import com.qualiapproche.contexte.dto.ReportSaisie;
import com.qualiapproche.contexte.dto.SuiviActionSaisie;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.entities.Preuve;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.PlanTraitementRepository;
import com.qualiapproche.contexte.utils.Saisie;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les actions du plan d'un enjeu, du brouillon à la solde.
 *
 * <p>Brouillons dans la fiche, elles sont engagées ensemble à la validation du plan ; ajoutée pendant
 * le traitement, une action l'est aussitôt. Leur circuit rend ensuite ses décisions par
 * {@link #surDecision}.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActionEnjeuService {

    static final int REPORTS_MAX = 2;

    private static final int INTITULE_MAX = 200;
    private static final int TEXTE_MAX = 2000;
    private static final int COURT_MAX = 500;
    private static final int VALEUR_MAX = 100;
    private static final Set<StatutAction> A_FAIRE = Set.of(StatutAction.A_REALISER, StatutAction.A_REAFFECTER);

    private final ActionEnjeuRepository depot;
    private final EnjeuRepository enjeux;
    private final PlanTraitementRepository plans;
    private final AccesAuxEnjeux acces;
    private final EnjeuService registre;
    private final Organisme organisme;
    private final Numerotation numerotation;
    private final CircuitDesActions circuit;
    private final CircuitDesEnjeux circuitDeLEnjeu;
    private final Preuves preuves;
    private final PresentationDesActions presentation;
    private final Journal journal;

    /** Toutes les actions des enjeux de la direction ; celles d'un enjeu confidentiel, à qui peut le voir ou en répond. */
    @Transactional(readOnly = true)
    public Page<ActionEnjeuDto> registre(FiltreActions f, Pageable page) {
        Specification<ActionEnjeu> filtres = Filtres.tous(
                Filtres.deLaDirection(DirectionCourante.exiger()),
                visibles(),
                Filtres.contient(List.of("numero", "intitule", "description"), f.texte()),
                f.statuts() == null || f.statuts().isEmpty() ? null : Filtres.parmi("statut", f.statuts()),
                Filtres.egal("enjeuId", f.enjeuId()),
                Filtres.egal("processusId", f.processusId()),
                Filtres.egal("responsableId", f.responsableId()),
                enRetard(f.enRetard()));
        Page<ActionEnjeu> trouvees = depot.findAll(filtres, Filtres.ordonnee(page, Sort.by("dateEcheance")));
        Map<UUID, Enjeu> sources = enjeux.findAllById(trouvees.stream().map(ActionEnjeu::getEnjeuId).distinct().toList())
                .stream().collect(Collectors.toMap(Enjeu::getId, Function.identity()));
        List<ActionEnjeuDto> lignes = presentation.toutes(trouvees.getContent(), sources);
        return new PageImpl<>(lignes, trouvees.getPageable(), trouvees.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ActionEnjeuDto lire(UUID id) {
        ActionEnjeu action = exiger(id);
        return presentation.une(action, enjeuDe(action));
    }

    /**
     * De quoi préremplir une action nouvelle d'après celle-ci. Rien n'est créé ; ni les dates ni le
     * responsable ne se reprennent, ils ne valent que pour le plan d'origine.
     */
    @Transactional(readOnly = true)
    public ActionSaisie modele(UUID id) {
        ActionEnjeu a = exiger(id);
        return new ActionSaisie(a.getIntitule(), a.getDescription(), a.getTypeAction(), a.getProcessusId(), null, null,
                a.getContributeurs(), null, null, a.getRessourcesHumaines(), a.getRessourcesMaterielles(), a.getRessourcesExternes(),
                a.getBudgetEstime(), a.getCritereEfficacite(), a.getValeurCible(), a.getMethodeVerification(), null,
                a.getMoyensSurveillance(), a.getFrequenceSuivi());
    }

    @Transactional
    public ActionEnjeuDto ajouter(UUID enjeuId, ActionSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        acces.exigerDePouvoirPlanifier(enjeu);
        PlanTraitement plan = plans.findByEnjeuId(enjeuId)
                .orElseThrow(() -> Saisie.conflit("Choisissez d'abord la stratégie de réponse à l'enjeu."));
        if (plan.getStrategie() == StrategieReponse.SURVEILLER) {
            throw Saisie.conflit("« Surveiller seulement » n'appelle aucune action : changez d'abord de stratégie.");
        }
        ActionEnjeu action = new ActionEnjeu();
        action.setEnjeuId(enjeuId);
        action.setDirectionId(enjeu.getDirectionId());
        action.setBoucle(plan.getNbBoucles());
        action.setStatut(StatutAction.BROUILLON);
        recopier(saisie, action, enjeu);
        boolean enTraitement = enjeu.getStatut() == StatutEnjeu.EN_TRAITEMENT;
        if (enTraitement) {
            exigerComplete(action);
            repousserLEvaluation(plan, action);
        }
        ActionEnjeu ajoutee = depot.save(action);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.CREATION, "action", null, ajoutee.getIntitule());
        if (enTraitement) {
            engager(ajoutee, enjeu);
            prevenir(enjeu, "L'action " + ajoutee.getNumero() + " « " + ajoutee.getIntitule() + " » a été ajoutée au plan.");
        }
        registre.informerLeCircuit(enjeu);
        return presentation.une(ajoutee, enjeu);
    }

    @Transactional
    public ActionEnjeuDto modifier(UUID id, ActionSaisie saisie) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = enjeuDe(action);
        exigerBrouillon(action, enjeu);
        recopier(saisie, action, enjeu);
        ActionEnjeu modifiee = depot.save(action);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, "action", null, modifiee.getIntitule());
        registre.informerLeCircuit(enjeu);
        return presentation.une(modifiee, enjeu);
    }

    @Transactional
    public void supprimer(UUID id) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = enjeuDe(action);
        exigerBrouillon(action, enjeu);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.SUPPRESSION, "action", action.getIntitule(), null);
        depot.delete(action);
        depot.flush();
        registre.informerLeCircuit(enjeu);
    }

    /**
     * Annule une action engagée. La décision revient à la gestion des enjeux ; le responsable de
     * l'enjeu, lui, la demande : son motif est retenu et le responsable qualité prévenu (RG-ENJ-160).
     */
    @Transactional
    public ActionEnjeuDto annuler(UUID id, String motif) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = verrouiller(action);
        if (!action.getStatut().enCours()) {
            throw Saisie.conflit("Seule une action en cours s'annule : celle-ci est « " + action.getStatut().libelle() + " ».");
        }
        if (!acces.conduit(enjeu)) {
            throw new BusinessException("Seuls le responsable de l'enjeu et le responsable qualité annulent une action.",
                    HttpStatus.FORBIDDEN);
        }
        String retenu = Saisie.borne(motif, TEXTE_MAX, "Le motif d'annulation");
        if (retenu != null) {
            action.setMotifAnnulation(retenu);
        }
        if (action.getMotifAnnulation() == null) {
            throw Saisie.refus("Le motif d'annulation est obligatoire.");
        }
        if (!acces.gere()) {
            ActionEnjeu demandee = depot.save(action);
            journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, "action." + action.getNumero(), null,
                    "Annulation demandée — " + action.getMotifAnnulation());
            prevenir(enjeu, "L'annulation de l'action " + action.getNumero() + " est demandée : " + action.getMotifAnnulation());
            return presentation.une(demandee, enjeu);
        }
        return presentation.une(solderParAnnulation(action, enjeu), enjeu);
    }

    /**
     * Rattache à un autre enjeu en traitement une action qui reste à réaliser (RG-ENJ-165).
     *
     * <p>Elle y repart sous un nouveau numéro et dans un nouveau circuit, au nom du responsable de cet
     * enjeu ; ici, elle est annulée en disant où elle est passée. La déplacer laisserait à l'ancien
     * responsable le soin de la réattribuer, et l'enjeu quitté sans rien qui termine son traitement.</p>
     */
    @Transactional
    public ActionEnjeuDto rattacher(UUID id, UUID cibleId) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = verrouiller(action);
        if (!acces.gere()) {
            throw new BusinessException("Rattacher une action à un autre enjeu demande la gestion des enjeux.", HttpStatus.FORBIDDEN);
        }
        if (action.getStatut() != StatutAction.A_REALISER) {
            throw Saisie.conflit("Seule une action à réaliser se rattache à un autre enjeu : celle-ci est « "
                    + action.getStatut().libelle() + " ».");
        }
        if (cibleId == null || cibleId.equals(enjeu.getId())) {
            throw Saisie.refus("Choisissez l'autre enjeu, celui qui reçoit l'action.");
        }
        Enjeu cible = acces.exiger(cibleId);
        PlanTraitement plan = plans.findByEnjeuId(cibleId).orElse(null);
        if (cible.isArchive() || cible.getStatut() != StatutEnjeu.EN_TRAITEMENT || plan == null) {
            throw Saisie.conflit("L'enjeu " + cible.getReference() + " n'est pas en traitement : il ne peut pas recevoir d'action.");
        }
        if (enjeu.isConfidentiel() && !cible.isConfidentiel()) {
            throw Saisie.conflit("L'action d'un enjeu confidentiel ne se rattache pas à un enjeu qui ne l'est pas : elle le trahirait.");
        }
        ActionEnjeu reprise = action.reprisePour(cibleId, plan.getNbBoucles());
        repousserLEvaluation(plan, reprise);
        ActionEnjeu engagee = depot.save(reprise);
        engager(engagee, cible);
        journal.action(EnjeuService.objet(cible), ActionJournal.CREATION, "action." + engagee.getNumero(), null,
                "Reprise de " + action.getNumero() + " (" + enjeu.getReference() + ")");
        prevenir(cible, "L'action " + engagee.getNumero() + " « " + engagee.getIntitule() + " » a été rattachée au plan.");
        registre.informerLeCircuit(cible);

        action.setMotifAnnulation("Rattachée à l'enjeu " + cible.getReference() + " sous le numéro " + engagee.getNumero());
        solderParAnnulation(action, enjeu);
        return presentation.une(engagee, cible);
    }

    private ActionEnjeu solderParAnnulation(ActionEnjeu action, Enjeu enjeu) {
        StatutAction avant = action.getStatut();
        action.setStatut(StatutAction.ANNULEE);
        ActionEnjeu annulee = depot.saveAndFlush(action);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.DECISION, "action." + annulee.getNumero(), avant,
                StatutAction.ANNULEE + " — " + annulee.getMotifAnnulation());
        circuit.oublier(annulee.getId());
        prevenir(enjeu, "L'action " + annulee.getNumero() + " est annulée : " + annulee.getMotifAnnulation());
        registre.informerLeCircuit(enjeu);
        return annulee;
    }

    /** Repousse l'échéance, deux fois au plus ; la vérification et l'évaluation du plan suivent s'il le faut (RG-ENJ-161). */
    @Transactional
    public ActionEnjeuDto reporter(UUID id, ReportSaisie saisie) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = enjeuDe(action);
        exigerDeSuivre(action, enjeu);
        exigerAFaire(action);
        if (action.getNbReports() >= REPORTS_MAX) {
            throw Saisie.conflit("L'échéance de cette action a déjà été reportée " + REPORTS_MAX + " fois.");
        }
        String motif = Saisie.obligatoire(saisie.motif(), TEXTE_MAX, "Le motif du report");
        LocalDate avant = action.getDateEcheance();
        if (saisie.dateEcheance() == null || !saisie.dateEcheance().isAfter(avant) || saisie.dateEcheance().isBefore(LocalDate.now())) {
            throw Saisie.refus("La nouvelle échéance doit être à venir et postérieure à l'actuelle (" + avant + ").");
        }
        action.setDateEcheance(saisie.dateEcheance());
        action.setNbReports(action.getNbReports() + 1);
        action.setDerniereRelance(null);
        if (action.getDateVerificationPrevue().isBefore(action.getDateEcheance())) {
            action.setDateVerificationPrevue(action.getDateEcheance());
        }
        plans.findByEnjeuId(enjeu.getId()).ifPresent(plan -> repousserLEvaluation(plan, action));
        ActionEnjeu reportee = depot.save(action);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, "action." + reportee.getNumero() + ".echeance", avant,
                reportee.getDateEcheance() + " — " + motif);
        circuit.decrire(reportee, enjeu);
        prevenir(enjeu, "L'échéance de l'action " + reportee.getNumero() + " est reportée au " + reportee.getDateEcheance()
                + " : " + motif);
        return presentation.une(reportee, enjeu);
    }

    @Transactional
    public ActionEnjeuDto suivre(UUID id, SuiviActionSaisie saisie) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = enjeuDe(action);
        exigerDeSuivre(action, enjeu);
        exigerAFaire(action);
        if (saisie.avancement() != null) {
            if (saisie.avancement() < 0 || saisie.avancement() > 100) {
                throw Saisie.refus("L'avancement va de 0 à 100 %.");
            }
            action.setAvancement(saisie.avancement());
        }
        if (saisie.budgetConsomme() != null) {
            action.setBudgetConsomme(montant(saisie.budgetConsomme(), "Le budget consommé"));
        }
        return presentation.une(depot.save(action), enjeu);
    }

    /** Confie l'action à quelqu'un d'autre tant qu'elle reste à réaliser ; déclinée, elle se réattribue dans son circuit. */
    @Transactional
    public ActionEnjeuDto confier(UUID id, UUID responsableId) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = enjeuDe(action);
        if (!acces.conduit(enjeu)) {
            throw new BusinessException("Seul le responsable de l'enjeu désigne celui d'une action.", HttpStatus.FORBIDDEN);
        }
        if (action.getStatut() != StatutAction.A_REALISER) {
            throw Saisie.conflit(action.getStatut() == StatutAction.A_REAFFECTER
                    ? "Cette action a été déclinée : désignez son nouveau responsable dans le circuit."
                    : "Le responsable d'une action « " + action.getStatut().libelle() + " » ne se change pas ici.");
        }
        if (responsableId == null) {
            throw Saisie.refus("Désignez le nouveau responsable de l'action.");
        }
        if (responsableId.equals(action.getResponsableId())) {
            return presentation.une(action, enjeu);
        }
        String ancien = action.getResponsableNom();
        action.setResponsableNom(organisme.exigerPersonne(responsableId.toString()));
        action.setResponsableId(responsableId);
        action.setDesigneParNom(SecurityUtils.getAuteurNom());
        ActionEnjeu confiee = depot.save(action);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, "action." + confiee.getNumero() + ".responsable",
                ancien, confiee.getResponsableNom());
        circuit.changerDeResponsable(confiee, enjeu);
        return presentation.une(confiee, enjeu);
    }

    @Transactional
    public PreuveDto joindre(UUID id, MultipartFile fichier) {
        ActionEnjeu action = exiger(id);
        Enjeu enjeu = enjeuDe(action);
        exigerDeSuivre(action, enjeu);
        exigerAFaire(action);
        Preuve preuve = preuves.deposer(fichier, id, enjeu.getReference());
        circuit.declarerLaPreuve(id, true);
        return PreuveDto.de(preuve);
    }

    @Transactional
    public void retirer(UUID id, UUID preuveId) {
        ActionEnjeu action = exiger(id);
        exigerDeSuivre(action, enjeuDe(action));
        exigerAFaire(action);
        preuves.supprimer(List.of(preuves.exiger(id, preuveId)));
        circuit.declarerLaPreuve(id, preuves.de(id).stream().anyMatch(p -> !p.getId().equals(preuveId)));
    }

    @Transactional(readOnly = true)
    public Preuve preuve(UUID id, UUID preuveId) {
        exiger(id);
        return preuves.exiger(id, preuveId);
    }

    /** Le plan est validé : chaque brouillon devient exécutoire. Rejouable : une action engagée ne l'est pas deux fois. */
    @Transactional
    public void engagerLePlan(Enjeu enjeu) {
        int boucle = plans.findByEnjeuId(enjeu.getId()).map(PlanTraitement::getNbBoucles).orElse(0);
        depot.findAllByEnjeuIdOrderByCreatedAtAsc(enjeu.getId()).stream()
                .filter(a -> a.getStatut() == StatutAction.BROUILLON).forEach(a -> {
                    // Préparée pendant une revue, elle portait encore la boucle du cycle précédent.
                    a.setBoucle(boucle);
                    engager(a, enjeu);
                });
    }

    /**
     * Applique une décision du circuit d'une action. L'enjeu est verrouillé d'abord : deux dernières
     * actions soldées en même temps ne verraient sinon ni l'une ni l'autre que le plan est terminé.
     */
    @Transactional
    public void surDecision(UUID id, String etat, String decision, String commentaire, Map<String, Object> champs) {
        ActionEnjeu action = depot.findById(id).orElse(null);
        if (action == null) {
            log.warn("Rappel du circuit pour une action inconnue : {}.", id);
            return;
        }
        Enjeu enjeu = verrouiller(action);
        String code = decision == null ? "" : decision.strip().toUpperCase(Locale.ROOT);
        StatutAction avant = action.getStatut();
        if (!action.suivre(code, etat, texte(champs, AbstractActionDeTraitement.CHAMP_CONSTAT), LocalDate.now())) {
            log.warn("Action {} (« {} ») : état « {} » (décision {}) sans effet.", action.getNumero(), avant, etat, code);
            return;
        }
        if (action.getStatut() == StatutAction.SOLDEE) {
            action.setAvancement(100);
        }
        if (AbstractActionDeTraitement.REAFFECTER.equals(code)) {
            changerDeResponsable(action, enjeu, texte(champs, AbstractActionDeTraitement.CHAMP_RESPONSABLE));
        }
        ActionEnjeu suivie = depot.saveAndFlush(action);
        String observation = Saisie.texte(commentaire);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.DECISION, "action." + suivie.getNumero(), avant,
                observation == null ? suivie.getStatut() : suivie.getStatut() + " — " + observation);
        registre.informerLeCircuit(enjeu);
    }

    private void changerDeResponsable(ActionEnjeu action, Enjeu enjeu, String designe) {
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
        action.setResponsableNom(organisme.nomOuRien(designe));
        action.setDesigneParNom(SecurityUtils.getAuteurNom());
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, "action." + action.getNumero() + ".responsable",
                ancien, action.getResponsableNom());
        circuit.decrire(action, enjeu);
    }

    private void engager(ActionEnjeu action, Enjeu enjeu) {
        action.setNumero(numerotation.action(enjeu.getDirectionId()));
        circuit.ouvrir(action, enjeu);
        action.setStatut(StatutAction.A_REALISER);
        action.setEngageeLe(LocalDate.now());
        depot.save(action);
    }

    /** L'action, si l'appelant voit son enjeu ou en est le responsable : il la réalise sans voir l'enjeu confidentiel. */
    private ActionEnjeu exiger(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id)
                .filter(a -> directionId.equals(a.getDirectionId()))
                .filter(a -> a.estConfieeA(SecurityUtils.getCurrentUserId()) && a.getStatut() != StatutAction.BROUILLON
                        || acces.visible(enjeuDe(a)))
                .orElseThrow(() -> Saisie.introuvable("Aucune action ne porte cet identifiant : " + id));
    }

    private Enjeu enjeuDe(ActionEnjeu action) {
        return enjeux.findById(action.getEnjeuId()).orElseThrow(() -> Saisie.introuvable("L'enjeu de cette action n'existe plus."));
    }

    private Enjeu verrouiller(ActionEnjeu action) {
        return enjeux.verrouiller(action.getEnjeuId()).orElseThrow(() -> Saisie.introuvable("L'enjeu de cette action n'existe plus."));
    }

    private void exigerBrouillon(ActionEnjeu action, Enjeu enjeu) {
        if (action.getStatut() != StatutAction.BROUILLON) {
            throw Saisie.conflit("L'action " + action.getNumero() + " est engagée : elle se reporte ou s'annule, elle ne se réécrit pas.");
        }
        acces.exigerDePouvoirPlanifier(enjeu);
    }

    private void exigerDeSuivre(ActionEnjeu action, Enjeu enjeu) {
        if (!action.estConfieeA(SecurityUtils.getCurrentUserId()) && !acces.conduit(enjeu)) {
            throw new BusinessException("Seuls le responsable de l'action et celui de l'enjeu la suivent.", HttpStatus.FORBIDDEN);
        }
    }

    private static void exigerAFaire(ActionEnjeu action) {
        if (!A_FAIRE.contains(action.getStatut())) {
            throw Saisie.conflit("Cette action est « " + action.getStatut().libelle() + " » : elle ne se suit que tant qu'elle reste à réaliser.");
        }
    }

    private static void exigerComplete(ActionEnjeu action) {
        List<String> manquants = ControleDuPlan.manquants(action);
        if (!manquants.isEmpty()) {
            throw Saisie.refus("Le traitement est engagé : l'action doit être complète. Il manque : " + String.join(", ", manquants) + ".");
        }
    }

    /** L'évaluation du plan ne peut pas précéder la vérification de ses actions. */
    private void repousserLEvaluation(PlanTraitement plan, ActionEnjeu action) {
        LocalDate verification = action.getDateVerificationPrevue();
        if (verification != null && plan.getDateEvaluationPrevue() != null && plan.getDateEvaluationPrevue().isBefore(verification)) {
            plan.setDateEvaluationPrevue(verification);
            plans.save(plan);
        }
    }

    private void prevenir(Enjeu enjeu, String constat) {
        circuitDeLEnjeu.demanderUnCourriel(enjeu.getId(), "enjeuPlanModifie", "RESPONSABLE_QUALITE", "@RESPONSABLE", constat);
    }

    private void recopier(ActionSaisie s, ActionEnjeu a, Enjeu enjeu) {
        a.setIntitule(Saisie.obligatoire(s.intitule(), INTITULE_MAX, "L'intitulé de l'action"));
        a.setDescription(Saisie.borne(s.description(), TEXTE_MAX, "La description"));
        a.setTypeAction(s.typeAction());
        a.setPriorite(s.priorite() != null ? s.priorite() : enjeu.getPriorite());
        if (!Objects.equals(s.processusId(), a.getProcessusId())) {
            a.setProcessusLibelle(s.processusId() == null ? null : organisme.exigerProcessus(s.processusId()).libelle());
            a.setProcessusId(s.processusId());
        }
        if (!Objects.equals(s.responsableId(), a.getResponsableId())) {
            a.setResponsableNom(s.responsableId() == null ? null : organisme.exigerPersonne(s.responsableId().toString()));
            a.setResponsableId(s.responsableId());
            a.setDesigneParNom(s.responsableId() == null ? null : SecurityUtils.getAuteurNom());
        }
        a.setContributeurs(Saisie.borne(s.contributeurs(), COURT_MAX, "Les contributeurs"));
        a.setDateDebutPrevue(s.dateDebutPrevue());
        a.setDateEcheance(s.dateEcheance() != null ? s.dateEcheance() : echeanceParDefaut(s.dateDebutPrevue(), enjeu.getPriorite()));
        a.setRessourcesHumaines(Saisie.borne(s.ressourcesHumaines(), TEXTE_MAX, "Les ressources humaines"));
        a.setRessourcesMaterielles(Saisie.borne(s.ressourcesMaterielles(), TEXTE_MAX, "Les ressources matérielles"));
        a.setRessourcesExternes(Saisie.borne(s.ressourcesExternes(), TEXTE_MAX, "Les ressources externes"));
        a.setBudgetEstime(montant(s.budgetEstime(), "Le budget estimé"));
        a.setCritereEfficacite(Saisie.borne(s.critereEfficacite(), TEXTE_MAX, "Le critère d'efficacité"));
        a.setValeurCible(Saisie.borne(s.valeurCible(), VALEUR_MAX, "La valeur cible"));
        a.setMethodeVerification(s.methodeVerification());
        a.setDateVerificationPrevue(s.dateVerificationPrevue());
        a.setMoyensSurveillance(Saisie.borne(s.moyensSurveillance(), TEXTE_MAX, "Les moyens de surveillance"));
        a.setFrequenceSuivi(s.frequenceSuivi());
        ControleDuPlan.verifierLesDates(a);
    }

    /** Trois, six ou douze mois selon la priorité de l'enjeu (RG-ENJ-154) ; sans début ni priorité, rien n'est supposé. */
    static LocalDate echeanceParDefaut(LocalDate debut, Priorite priorite) {
        if (debut == null || priorite == null) {
            return null;
        }
        return debut.plusMonths(switch (priorite) {
            case HAUTE -> 3;
            case MOYENNE -> 6;
            case BASSE -> 12;
        });
    }

    private static BigDecimal montant(BigDecimal valeur, String champ) {
        if (valeur != null && valeur.signum() < 0) {
            throw Saisie.refus(champ + " ne peut pas être négatif.");
        }
        return valeur;
    }

    private static String texte(Map<String, Object> champs, String nom) {
        Object valeur = champs.get(nom);
        return valeur == null ? null : Saisie.texte(valeur.toString());
    }

    private Specification<ActionEnjeu> visibles() {
        Specification<Enjeu> visibles = acces.visibles();
        if (visibles == null) {
            return null;
        }
        String moi = SecurityUtils.getCurrentUserId();
        return (action, requete, cb) -> {
            Subquery<UUID> montrables = requete.subquery(UUID.class);
            Root<Enjeu> enjeu = montrables.from(Enjeu.class);
            montrables.select(enjeu.get("id")).where(visibles.toPredicate(enjeu, null, cb));
            return cb.or(action.get("enjeuId").in(montrables), cb.and(cb.equal(action.get("responsableId").as(String.class), moi == null ? "" : moi),
                    cb.notEqual(action.get("statut"), StatutAction.BROUILLON)));
        };
    }

    private static Specification<ActionEnjeu> enRetard(Boolean enRetard) {
        return !Boolean.TRUE.equals(enRetard) ? null
                : (action, requete, cb) -> cb.and(cb.lessThan(action.get("dateEcheance"), LocalDate.now()),
                        cb.isNull(action.get("dateRealisation")), action.get("statut").in(A_FAIRE));
    }
}
