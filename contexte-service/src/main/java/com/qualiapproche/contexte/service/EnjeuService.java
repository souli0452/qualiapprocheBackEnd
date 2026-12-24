package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.contexte.dto.CategorieDto;
import com.qualiapproche.contexte.dto.DoublonDto;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.EnjeuResumeDto;
import com.qualiapproche.contexte.dto.EnjeuSaisie;
import com.qualiapproche.contexte.dto.EvaluationDto;
import com.qualiapproche.contexte.dto.FiltreEnjeux;
import com.qualiapproche.contexte.dto.LigneDeJournalDto;
import com.qualiapproche.contexte.dto.RepereDto;
import com.qualiapproche.contexte.dto.RevueDto;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.MethodeIdentification;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.EvaluationRepository;
import com.qualiapproche.contexte.repository.FacteurRepository;
import com.qualiapproche.contexte.repository.RepereRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import com.qualiapproche.contexte.utils.Saisie;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Le registre des enjeux et la vie d'une fiche hors du circuit. */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnjeuService {

    static final String ENTITE = "Enjeu";

    private static final int INTITULE_MIN = 10;
    private static final int INTITULE_MAX = 200;
    private static final int DESCRIPTION_MAX = 5000;
    private static final int TEXTE_MAX = 2000;
    private static final int COURT_MAX = 255;
    private static final int DOUBLONS_MAX = 5;
    static final Set<StatutAction> ACTIONS_EN_COURS = Set.of(StatutAction.A_REALISER, StatutAction.A_REAFFECTER,
            StatutAction.REALISATION_A_VERIFIER, StatutAction.EFFICACITE_A_MESURER);

    private final EnjeuRepository depot;
    private final EvaluationRepository evaluations;
    private final CategorieRepository categories;
    private final RepereRepository reperes;
    private final FacteurRepository facteurs;
    private final ParametrageService parametrage;
    private final Organisme organisme;
    private final Numerotation numerotation;
    private final Journal journal;
    private final CircuitDesEnjeux circuit;
    private final AccesAuxEnjeux acces;
    private final LectureDuTraitement traitements;
    private final ActionEnjeuRepository actions;
    private final RevueRepository revues;

    @Transactional(readOnly = true)
    public Page<EnjeuResumeDto> registre(FiltreEnjeux f, Pageable page) {
        Map<UUID, Categorie> connues = categoriesDe(DirectionCourante.exiger());
        return depot.findAll(filtres(f), Filtres.ordonnee(page, Sort.by(Sort.Direction.DESC, "reference")))
                .map(e -> EnjeuResumeDto.de(e, connues));
    }

    /** Les enjeux que l'appelant peut voir parmi ceux que le filtre retient, tous : pour un export ou un tableau de bord. */
    @Transactional(readOnly = true)
    public List<Enjeu> selection(FiltreEnjeux f) {
        return depot.findAll(filtres(f), Sort.by("reference"));
    }

    @Transactional(readOnly = true)
    public Map<UUID, Categorie> categoriesDe(UUID directionId) {
        return categories.findAllByDirectionIdOrderByOrdreAscLibelleAsc(directionId).stream()
                .collect(Collectors.toMap(Categorie::getId, Function.identity()));
    }

    private Specification<Enjeu> filtres(FiltreEnjeux f) {
        return Filtres.tous(
                Filtres.deLaDirection(DirectionCourante.exiger()),
                acces.visibles(),
                Filtres.egal("archive", f.archives()),
                Filtres.contient(List.of("reference", "intitule", "description"), f.texte()),
                f.statuts() == null || f.statuts().isEmpty() ? null : Filtres.parmi("statut", f.statuts()),
                Filtres.egal("type", f.type()),
                Filtres.egal("categorieId", f.categorieId()),
                Filtres.egal("sens", f.sens()),
                Filtres.egal("priorite", f.priorite()),
                Filtres.egal("responsableId", Saisie.texte(f.responsableId())),
                Filtres.egal("lieClimat", f.lieClimat()),
                surLeProcessus(f.processusId()),
                enRetard(f.revueEnRetard()));
    }

    @Transactional
    public EnjeuDto lire(UUID id) {
        return versDto(acces.exiger(id));
    }

    @Transactional
    public EnjeuDto creer(EnjeuSaisie saisie) {
        return versDto(enregistrerNouveau(saisie, MethodeIdentification.DIRECTE));
    }

    /** Crée le brouillon et ouvre son circuit ; l'analyse dont il est issu, s'il y en a une, dit la méthode. */
    @Transactional
    public Enjeu enregistrerNouveau(EnjeuSaisie saisie, MethodeIdentification methode) {
        UUID directionId = DirectionCourante.exiger();
        Enjeu enjeu = new Enjeu();
        enjeu.setDirectionId(directionId);
        enjeu.setStatut(StatutEnjeu.BROUILLON);
        enjeu.setMethodeIdentification(methode);
        recopier(saisie, enjeu);
        if (enjeu.getEntites().isEmpty()) {
            enjeu.getEntites().add(organisme.organismeEntier());
        }
        enjeu.setReference(numerotation.enjeu(directionId));
        Enjeu cree = depot.save(enjeu);
        journal.action(objet(cree), ActionJournal.CREATION, null, null, cree.getIntitule());
        circuit.ouvrir(cree);
        informerLeCircuit(cree);
        return cree;
    }

    @Transactional
    public EnjeuDto modifier(UUID id, EnjeuSaisie saisie) {
        Enjeu enjeu = acces.exiger(id);
        acces.exigerModifiable(enjeu);
        String responsableAvant = enjeu.getResponsableId();
        String responsableApres = Saisie.texte(saisie.responsableId());
        if (AccesAuxEnjeux.SOUS_EXAMEN.contains(enjeu.getStatut()) && !Objects.equals(responsableAvant, responsableApres)
                && !acces.gere()) {
            throw new BusinessException(enjeu.getStatut() == StatutEnjeu.EN_EVALUATION
                    ? "Pour passer la main, refusez la responsabilité dans le circuit : le responsable qualité désignera quelqu'un d'autre."
                    : "Pour passer la main pendant une revue, adressez-vous au responsable qualité.", HttpStatus.FORBIDDEN);
        }
        if (enjeu.isConfidentiel() && !Boolean.TRUE.equals(saisie.confidentiel()) && !acces.voitLesConfidentiels()) {
            throw new BusinessException("Lever la confidentialité d'un enjeu demande l'accès aux enjeux confidentiels.",
                    HttpStatus.FORBIDDEN);
        }
        Map<String, Object> avant = enjeu.releve();
        recopier(saisie, enjeu);
        Enjeu modifie = depot.save(enjeu);
        journal.modifications(objet(modifie), avant, modifie.releve());
        if (!Objects.equals(responsableAvant, modifie.getResponsableId())) {
            circuit.designerTitulaire(modifie.getId(), modifie.getResponsableId());
        }
        informerLeCircuit(modifie);
        return versDto(modifie);
    }

    /** Supprime un brouillon jamais soumis et que rien ne cite ; tout autre enjeu s'archive (RG-ENJ-090, 091). */
    @Transactional
    public void supprimer(UUID id) {
        Enjeu enjeu = acces.exiger(id);
        acces.exigerModifiable(enjeu);
        if (enjeu.getStatut() != StatutEnjeu.BROUILLON) {
            throw Saisie.conflit("Seul un brouillon se supprime : un enjeu soumis se rejette ou s'archive.");
        }
        if (facteurs.existsByEnjeuId(id)) {
            throw Saisie.conflit("Cet enjeu est issu d'un facteur d'analyse : son lien se conserve, il ne peut pas être supprimé.");
        }
        journal.action(objet(enjeu), ActionJournal.SUPPRESSION, null, enjeu.getIntitule(), null);
        traitements.effacer(id);
        depot.delete(enjeu);
        circuit.oublier(id);
    }

    /** Sort un enjeu des vues courantes, sans rien effacer (RG-ENJ-090). */
    @Transactional
    public EnjeuDto archiver(UUID id, String motif) {
        Enjeu enjeu = acces.exiger(id);
        if (!acces.gere()) {
            throw new BusinessException("L'archivage d'un enjeu demande la gestion des enjeux.", HttpStatus.FORBIDDEN);
        }
        if (enjeu.isArchive()) {
            throw Saisie.conflit("Cet enjeu est déjà archivé.");
        }
        if (actions.existsByEnjeuIdAndStatutIn(id, ACTIONS_EN_COURS)) {
            throw Saisie.conflit("Cet enjeu a des actions en cours : annulez-les ou rattachez-les à un autre enjeu avant de l'archiver.");
        }
        if (!enjeu.getStatut().termine()) {
            throw Saisie.conflit("Le circuit de cet enjeu est en cours : il ne s'archive qu'une fois validé ou rejeté.");
        }
        enjeu.setMotifArchivage(Saisie.obligatoire(motif, TEXTE_MAX, "Le motif d'archivage"));
        enjeu.setArchive(true);
        Enjeu archive = depot.save(enjeu);
        journal.action(objet(archive), ActionJournal.ARCHIVAGE, "archive", null, archive.getMotifArchivage());
        if (StatutEnjeu.VALIDES.contains(archive.getStatut())) {
            circuit.annoncerLaModification(archive);
        }
        return versDto(archive);
    }

    /** Les enjeux déjà au registre dont l'intitulé ressemble à celui-ci ; rien n'est bloqué (RG-ENJ-060). */
    @Transactional(readOnly = true)
    public List<DoublonDto> doublons(String intitule, UUID sauf) {
        if (Saisie.texte(intitule) == null) {
            return List.of();
        }
        return depot.findAllByDirectionIdAndStatutNot(DirectionCourante.exiger(), StatutEnjeu.REJETE).stream()
                .filter(e -> !e.getId().equals(sauf))
                .filter(acces::visible)
                .map(e -> new DoublonDto(e.getId(), e.getReference(), e.getIntitule(), e.getStatut(), e.isArchive(),
                        Similarite.entre(intitule, e.getIntitule())))
                .filter(d -> d.similarite() >= Similarite.SEUIL)
                .sorted(Comparator.comparingDouble(DoublonDto::similarite).reversed())
                .limit(DOUBLONS_MAX)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LigneDeJournalDto> historique(UUID id) {
        Enjeu enjeu = acces.exiger(id);
        return journal.de(enjeu.getDirectionId(), enjeu.getId());
    }

    /** Déclare au moteur les faits qui ont changé, et lui redonne la description du dossier. */
    @Transactional
    public void informerLeCircuit(Enjeu enjeu) {
        ConfigurationEnjeux reglages = parametrage.reglages(enjeu.getDirectionId());
        EtatDuTraitement traitement = traitements.de(enjeu.getId());
        Revue revue = enRevue(enjeu);
        Set<FaitsDeLEnjeu> etablis = revue == null ? FaitsDeLEnjeu.etablis(enjeu, reglages, traitement)
                : FaitsDeLEnjeu.etablisEnRevue(enjeu, revue, reglages, traitement);
        circuit.declarer(enjeu.getId(), FaitsDeLEnjeu.lire(enjeu.getFaits()), etablis);
        enjeu.setFaits(FaitsDeLEnjeu.ecrire(etablis));
        String categorie = enjeu.getCategorieId() == null ? null
                : categories.findById(enjeu.getCategorieId()).map(Categorie::getLibelle).orElse(null);
        circuit.decrire(enjeu.getId(), DescriptionDeLEnjeu.de(enjeu, categorie,
                casDArbitrage(enjeu, revue, reglages, traitement), traitement, revue));
    }

    /** La fiche telle que l'écran la montre, avec ce que l'appelant peut y faire. */
    @Transactional
    public EnjeuDto versDto(Enjeu e) {
        ConfigurationEnjeux reglages = parametrage.reglages(e.getDirectionId());
        EtatDuTraitement traitement = traitements.de(e.getId());
        CategorieDto categorie = categorie(e.getCategorieId());
        CategorieDto sousCategorie = categorie(e.getSousCategorieId());
        List<RepereDto> rattachements = e.getReperes().isEmpty() ? List.of()
                : reperes.findAllByDirectionIdAndIdIn(e.getDirectionId(), e.getReperes()).stream().map(RepereDto::de).toList();
        EvaluationDto derniere = evaluations.findFirstByEnjeuIdOrderByCreatedAtDesc(e.getId()).map(EvaluationDto::de).orElse(null);
        boolean modifiable = acces.modifiable(e);
        Revue revue = enRevue(e);
        boolean surveille = !e.isArchive() && StatutEnjeu.VALIDES.contains(e.getStatut());
        return new EnjeuDto(e.getId(), e.getReference(), e.getIntitule(), e.getDescription(), e.getType(), categorie,
                sousCategorie, e.getSens(), e.getMethodeIdentification(), e.getOrigine(), e.getOriginePrecision(),
                e.getDateIdentification(), e.getHorizon(), e.getTendance(), e.getLieClimat(), e.getLieClimatExplication(),
                e.isConfidentiel(), e.getInfluence(), List.copyOf(e.getEntites()), List.copyOf(e.getProcessus()), rattachements,
                e.getNiveauPertinence(), e.getScore(), e.getJustification(), e.getPriorite(), e.getResponsableId(),
                e.getResponsableNom(), e.getSurveillantId(), e.getSurveillantNom(), e.getModalitesSurveillance(),
                e.getFrequenceMois(), e.getDateDerniereRevue(), e.getDateProchaineRevue(), EnjeuResumeDto.enRetard(e),
                e.getStatut(), e.getStatut().libelle(), e.isArchive(), e.getMotifArchivage(), e.getCreatedById(),
                e.getCurrentUserfullName(), e.getCreatedAt(), ControleDeLaFiche.manquantsPourSoumettre(e),
                e.getStatut() == StatutEnjeu.A_REEXAMINER ? List.of() : ControleDeLaFiche.manquantsPourValider(e, traitement),
                casDArbitrage(e, revue, reglages, traitement), derniere, modifiable,
                acces.evaluable(e), !e.isArchive() && e.getStatut().termine() && acces.gere(),
                modifiable && e.getStatut() == StatutEnjeu.BROUILLON && !facteurs.existsByEnjeuId(e.getId()),
                e.getEvolutionConstatee(), revue == null ? null : versDto(e, revue),
                surveille && e.getDateProchaineRevue() != null && !e.isRevueReportee() && acces.gere(),
                e.isArchive() && e.getStatut() != StatutEnjeu.REJETE && acces.gere(),
                acces.jugeEtPartie(e) ? "Vous êtes le créateur ou le responsable de cet enjeu : faites-le valider par un cosignataire." : null);
    }

    /** Une revue en cours, avec ce qu'il lui manque et ce qui la mènera devant la direction. */
    RevueDto versDto(Enjeu e, Revue revue) {
        EtatDuTraitement traitement = traitements.de(e.getId());
        return RevueDto.de(revue, ControleDeLaRevue.manquants(e, revue, traitement),
                ControleDeLaRevue.casDArbitrage(e, revue, parametrage.reglages(e.getDirectionId()), traitement));
    }

    private Revue enRevue(Enjeu e) {
        return e.getStatut() != StatutEnjeu.A_REEXAMINER ? null : revues.findByEnjeuIdAndDateClotureIsNull(e.getId()).orElse(null);
    }

    private static List<String> casDArbitrage(Enjeu e, Revue revue, ConfigurationEnjeux reglages, EtatDuTraitement traitement) {
        return revue == null ? ControleDeLaFiche.casDArbitrage(e, reglages, traitement)
                : ControleDeLaRevue.casDArbitrage(e, revue, reglages, traitement);
    }

    static Journal.Objet objet(Enjeu e) {
        return new Journal.Objet(ENTITE, e.getId(), e.getReference(), e.getDirectionId());
    }

    private void recopier(EnjeuSaisie s, Enjeu e) {
        String intitule = Saisie.motive(s.intitule(), INTITULE_MIN, "L'intitulé");
        e.setIntitule(Saisie.borne(intitule, INTITULE_MAX, "L'intitulé"));
        if (s.type() == null) {
            throw Saisie.refus("Précisez si l'enjeu est interne ou externe.");
        }
        Set<UUID> categoriesPortees = new HashSet<>(Arrays.asList(e.getCategorieId(), e.getSousCategorieId()));
        parametrage.verifierCategories(s.categorieId(), s.sousCategorieId(), s.type(), categoriesPortees);
        LocalDate date = s.dateIdentification() != null ? s.dateIdentification()
                : e.getDateIdentification() != null ? e.getDateIdentification() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) {
            throw Saisie.refus("La date d'identification ne peut pas être postérieure à aujourd'hui.");
        }
        if (s.frequenceMois() != null && !ParametrageService.FREQUENCES.contains(s.frequenceMois())) {
            throw Saisie.refus("La fréquence de réévaluation doit être de 1, 3, 6, 12 ou 24 mois.");
        }
        e.setType(s.type());
        e.setCategorieId(s.categorieId());
        e.setSousCategorieId(s.sousCategorieId());
        e.setDescription(Saisie.borne(s.description(), DESCRIPTION_MAX, "La description"));
        e.setSens(s.sens());
        e.setOrigine(s.origine());
        e.setOriginePrecision(Saisie.borne(s.originePrecision(), COURT_MAX, "La précision de l'origine"));
        e.setDateIdentification(date);
        e.setHorizon(s.horizon());
        e.setTendance(s.tendance());
        e.setLieClimat(s.lieClimat());
        e.setLieClimatExplication(Boolean.TRUE.equals(s.lieClimat())
                ? Saisie.borne(s.lieClimatExplication(), TEXTE_MAX, "L'explication du lien climatique") : null);
        e.setConfidentiel(Boolean.TRUE.equals(s.confidentiel()));
        e.setInfluence(Saisie.borne(s.influence(), TEXTE_MAX, "L'influence"));
        e.setModalitesSurveillance(Saisie.borne(s.modalitesSurveillance(), TEXTE_MAX, "Les modalités de surveillance"));
        e.setFrequenceMois(s.frequenceMois());
        accorder(e.getEntites(), s.entiteIds(), organisme::exigerEntite);
        accorder(e.getProcessus(), s.processusIds(), organisme::exigerProcessus);
        Set<UUID> choisis = sansNul(s.repereIds());
        parametrage.verifierReperes(choisis, e.getReperes());
        e.getReperes().retainAll(choisis);
        e.getReperes().addAll(choisis);
        String responsable = Saisie.texte(s.responsableId());
        if (!Objects.equals(responsable, e.getResponsableId())) {
            e.setResponsableNom(responsable == null ? null : organisme.exigerPersonne(responsable));
            e.setResponsableId(responsable);
        }
        String surveillant = Saisie.texte(s.surveillantId());
        if (!Objects.equals(surveillant, e.getSurveillantId())) {
            e.setSurveillantNom(surveillant == null ? null : organisme.exigerPersonne(surveillant));
            e.setSurveillantId(surveillant);
        }
    }

    /** Accorde les structures de la fiche à celles choisies : seules les nouvelles se vérifient au référentiel. */
    private static void accorder(Set<StructureConcernee> portees, Set<UUID> choisies, Function<UUID, StructureConcernee> exiger) {
        Set<UUID> ids = sansNul(choisies);
        portees.removeIf(p -> !ids.contains(p.structureId()));
        Set<UUID> deja = portees.stream().map(StructureConcernee::structureId).collect(Collectors.toSet());
        ids.stream().filter(id -> !deja.contains(id)).map(exiger).forEach(portees::add);
    }

    private static Set<UUID> sansNul(Set<UUID> ids) {
        return ids == null ? Set.of() : ids.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private CategorieDto categorie(UUID id) {
        return id == null ? null : categories.findById(id).map(CategorieDto::de).orElse(null);
    }

    private static Specification<Enjeu> surLeProcessus(UUID processusId) {
        return processusId == null ? null : (enjeu, requete, cb) -> {
            Subquery<UUID> lies = requete.subquery(UUID.class);
            Root<Enjeu> lie = lies.from(Enjeu.class);
            lies.select(lie.get("id")).where(cb.equal(lie.join("processus").get("structureId"), processusId));
            return enjeu.get("id").in(lies);
        };
    }

    private static Specification<Enjeu> enRetard(Boolean enRetard) {
        return !Boolean.TRUE.equals(enRetard) ? null
                : (enjeu, requete, cb) -> cb.lessThan(enjeu.get("dateProchaineRevue"), LocalDate.now());
    }
}
