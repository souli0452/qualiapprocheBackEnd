package com.qualiapproche.contexte.service;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.dto.ElementLieDto;
import com.qualiapproche.contexte.dto.EnjeuResumeDto;
import com.qualiapproche.contexte.dto.FiltreEnjeux;
import com.qualiapproche.contexte.dto.MoisDto;
import com.qualiapproche.contexte.dto.PertinenceValidee;
import com.qualiapproche.contexte.dto.RepartitionDto;
import com.qualiapproche.contexte.dto.TableauDirectionDto;
import com.qualiapproche.contexte.dto.TableauPiloteDto;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.EvaluationEfficacite;
import com.qualiapproche.contexte.entities.LigneDeJournal;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatEfficacite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EvaluationEfficaciteRepository;
import com.qualiapproche.contexte.repository.JournalRepository;
import com.qualiapproche.contexte.repository.ReleveRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Les indicateurs du module, sur les enjeux que l'appelant peut voir. */
@Service
@RequiredArgsConstructor
public class TableauDeBordService {

    static final int MOIS_OBSERVES = 12;
    private static final int RETARD_IMPORTANT = 30;
    private static final int JOURS_DE_RELEVES = 90;
    private static final int HORIZON_MAX = 365;
    private static final Set<StatutEnjeu> HORS_REGISTRE = Set.of(StatutEnjeu.BROUILLON, StatutEnjeu.REJETE);
    private static final Set<StatutAction> NON_COMPTEES = Set.of(StatutAction.BROUILLON, StatutAction.ANNULEE);

    private final EnjeuService enjeux;
    private final RevueRepository revues;
    private final ReleveRepository releves;
    private final ActionEnjeuRepository actions;
    private final EvaluationEfficaciteRepository evaluations;
    private final JournalRepository journal;
    private final ClimatService climat;
    private final LiensAvecLesRisques liens;

    @Transactional(readOnly = true)
    public TableauDirectionDto direction(TypeEnjeu type, UUID categorieId, UUID processusId) {
        UUID directionId = DirectionCourante.exiger();
        LocalDate jour = LocalDate.now();
        List<Enjeu> actifs = enjeux.selection(FiltreEnjeux.portant(type, categorieId, processusId, false)).stream()
                .filter(e -> !HORS_REGISTRE.contains(e.getStatut())).toList();
        List<Enjeu> archives = enjeux.selection(FiltreEnjeux.portant(type, categorieId, processusId, true));
        Map<UUID, Revue> enCours = revuesEnCours(directionId);
        List<Enjeu> pertinents = actifs.stream().filter(e -> niveau(e, enCours) == NiveauPertinence.PERTINENT).toList();
        long ecartes = actifs.stream().filter(e -> niveau(e, enCours) == NiveauPertinence.NON_PERTINENT).count();
        Set<UUID> connus = Stream.concat(actifs.stream(), archives.stream()).map(Enjeu::getId).collect(Collectors.toSet());
        long internes = actifs.stream().filter(e -> e.getType() == TypeEnjeu.INTERNE).count();
        return new TableauDirectionDto(actifs.size(), internes, actifs.size() - internes, pertinents.size(),
                Texte.part(pertinents.size(), pertinents.size() + ecartes),
                pertinents.stream().filter(e -> priorite(e, enCours) == Priorite.HAUTE).count(),
                parCategorie(pertinents, enjeux.categoriesDe(directionId)),
                actifs.stream().filter(e -> aReevaluer(e, jour)).count(),
                evolution(directionId, Stream.concat(actifs.stream(), archives.stream()).toList(), connus, jour),
                risques(directionId, pertinents), surveillance(pertinents, jour),
                conformite(directionId, actifs, pertinents, jour), actions(directionId, connus, jour),
                efficacite(directionId, connus, jour));
    }

    /**
     * @param processusId un processus ; sans lui, celui auquel l'appelant est rattaché, et tout ce dont il répond
     * @param horizon     combien de jours à l'avance montrer les revues à venir
     */
    @Transactional(readOnly = true)
    public TableauPiloteDto pilote(UUID processusId, int horizon) {
        if (horizon < 1 || horizon > HORIZON_MAX) {
            throw Saisie.refus("L'horizon va de 1 à " + HORIZON_MAX + " jours.");
        }
        UUID directionId = DirectionCourante.exiger();
        LocalDate jour = LocalDate.now();
        String mien = processusId != null ? processusId.toString() : SecurityUtils.getCurrentUserStructureId();
        Map<UUID, Enjeu> visibles = enjeux.selection(FiltreEnjeux.portant(null, null, null, false)).stream()
                .collect(Collectors.toMap(Enjeu::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Enjeu> suivis = visibles.values().stream()
                .filter(e -> e.getProcessus().stream().anyMatch(p -> p.structureId().toString().equals(mien))
                        || processusId == null && (AccesAuxEnjeux.estLui(e.getResponsableId()) || AccesAuxEnjeux.estLui(e.getSurveillantId())))
                .toList();
        Map<UUID, Categorie> categories = enjeux.categoriesDe(directionId);
        LocalDate limite = jour.plusDays(horizon);
        List<TableauPiloteDto.LienDto> lies = new ArrayList<>();
        Optional<Map<UUID, List<ElementLieDto>>> connus = liens.parEnjeu(directionId);
        connus.ifPresent(parEnjeu -> suivis.forEach(e -> parEnjeu.getOrDefault(e.getId(), List.of())
                .forEach(element -> lies.add(new TableauPiloteDto.LienDto(e.getReference(), element)))));
        // Une action se réalise dans un processus qui n'est pas toujours celui de son enjeu.
        List<ActionEnjeu> suivies = actions.findAllByDirectionIdAndStatutNotIn(directionId, NON_COMPTEES).stream()
                .filter(a -> visibles.containsKey(a.getEnjeuId()))
                .filter(a -> a.getProcessusId() != null && a.getProcessusId().toString().equals(mien)
                        || processusId == null && a.estConfieeA(SecurityUtils.getCurrentUserId())).toList();
        Map<StatutAction, Long> parStatut = suivies.stream()
                .collect(Collectors.groupingBy(ActionEnjeu::getStatut, TreeMap::new, Collectors.counting()));
        return new TableauPiloteDto(resumes(suivis.stream(), categories),
                resumes(suivis.stream().filter(e -> aMettreAJour(e, processusId)), categories),
                resumes(suivis.stream().filter(e -> StatutEnjeu.VALIDES.contains(e.getStatut()) && e.getDateProchaineRevue() != null
                        && !e.getDateProchaineRevue().isAfter(limite)).sorted(Comparator.comparing(Enjeu::getDateProchaineRevue)), categories),
                connus.isPresent(), lies,
                parStatut.entrySet().stream().map(s -> new RepartitionDto(s.getKey().libelle(), s.getValue())).toList(),
                suivies.stream().filter(a -> a.enRetard(jour)).count(),
                suivies.stream().filter(a -> a.getStatut().enCours())
                        .sorted(Comparator.comparing(ActionEnjeu::getDateEcheance, Comparator.nullsLast(Comparator.naturalOrder())))
                        .map(a -> new TableauPiloteDto.ActionDto(a.getId(), a.getEnjeuId(), visibles.get(a.getEnjeuId()).getReference(),
                                a.getNumero(), a.getIntitule(), a.getResponsableNom(), a.getDateEcheance(), a.getStatut().libelle(),
                                a.enRetard(jour))).toList());
    }

    private static List<EnjeuResumeDto> resumes(Stream<Enjeu> retenus, Map<UUID, Categorie> categories) {
        return retenus.map(e -> EnjeuResumeDto.de(e, categories)).toList();
    }

    /** À évaluer ou à réexaminer : par l'appelant, ou par quiconque si c'est un processus qu'on regarde. */
    private static boolean aMettreAJour(Enjeu e, UUID processusId) {
        return AccesAuxEnjeux.SOUS_EXAMEN.contains(e.getStatut()) && !e.isRevueSoumise()
                && (processusId != null || AccesAuxEnjeux.estLui(e.getResponsableId()));
    }

    private static boolean aReevaluer(Enjeu e, LocalDate jour) {
        return e.getStatut() == StatutEnjeu.A_REEXAMINER || e.getDateProchaineRevue() != null && e.getDateProchaineRevue().isBefore(jour);
    }

    Map<UUID, Revue> revuesEnCours(UUID directionId) {
        return revues.findAllByDirectionIdAndDateClotureIsNull(directionId).stream()
                .collect(Collectors.toMap(Revue::getEnjeuId, Function.identity()));
    }

    /** La pertinence acquise : un enjeu en traitement l'a déjà, un enjeu en revue garde la précédente. */
    static NiveauPertinence niveau(Enjeu e, Map<UUID, Revue> enCours) {
        return switch (e.getStatut()) {
            case PERTINENT, EN_TRAITEMENT, A_EVALUER_EFFICACITE -> NiveauPertinence.PERTINENT;
            case NON_PERTINENT, A_REEXAMINER -> PertinenceValidee.de(e, enCours.get(e.getId())).niveau();
            default -> null;
        };
    }

    static Priorite priorite(Enjeu e, Map<UUID, Revue> enCours) {
        Revue revue = enCours.get(e.getId());
        return revue == null ? e.getPriorite() : revue.getPrioriteAvant();
    }

    private static List<RepartitionDto> parCategorie(List<Enjeu> pertinents, Map<UUID, Categorie> categories) {
        return pertinents.stream().map(e -> categories.get(e.getCategorieId())).map(c -> c == null ? "Sans catégorie" : c.getLibelle())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting())).entrySet().stream()
                .map(c -> new RepartitionDto(c.getKey(), c.getValue()))
                .sorted(Comparator.comparingLong(RepartitionDto::nombre).reversed().thenComparing(RepartitionDto::libelle)).toList();
    }

    private List<MoisDto> evolution(UUID directionId, List<Enjeu> tous, Set<UUID> connus, LocalDate jour) {
        YearMonth premier = YearMonth.from(jour).minusMonths(MOIS_OBSERVES - 1L);
        List<LigneDeJournal> lignes = journal.findAllByDirectionIdAndEntiteTypeAndChampInAndCreatedAtGreaterThanEqualOrderByCreatedAt(
                        directionId, EnjeuService.ENTITE, Set.of("pertinence", "archive"), premier.atDay(1).atStartOfDay()).stream()
                .filter(l -> connus.contains(l.getEntiteId())).toList();
        List<MoisDto> mois = new ArrayList<>();
        for (int i = 0; i < MOIS_OBSERVES; i++) {
            YearMonth m = premier.plusMonths(i);
            List<LigneDeJournal> duMois = lignes.stream().filter(l -> YearMonth.from(l.getCreatedAt()).equals(m)).toList();
            mois.add(new MoisDto(m.toString(), tous.stream().filter(e -> YearMonth.from(e.getCreatedAt()).equals(m)).count(),
                    duMois.stream().filter(l -> devient(l, NiveauPertinence.PERTINENT)).count(),
                    duMois.stream().filter(l -> devient(l, NiveauPertinence.NON_PERTINENT)).count(),
                    duMois.stream().filter(TableauDeBordService::archivage).count()));
        }
        return mois;
    }

    private static boolean devient(LigneDeJournal ligne, NiveauPertinence niveau) {
        return "pertinence".equals(ligne.getChamp()) && niveau.name().equals(ligne.getNouvelleValeur());
    }

    static boolean archivage(LigneDeJournal ligne) {
        return ligne.getAction() == ActionJournal.ARCHIVAGE || ligne.getAction() == ActionJournal.FUSION;
    }

    private TableauDirectionDto.Risques risques(UUID directionId, List<Enjeu> pertinents) {
        Map<UUID, List<ElementLieDto>> parEnjeu = liens.parEnjeu(directionId).orElse(null);
        if (parEnjeu == null) {
            return new TableauDirectionDto.Risques(false, 0, 0, null);
        }
        // Un même risque peut découler de plusieurs enjeux : il ne compte qu'une fois.
        Map<UUID, TypeElementLie> elements = new HashMap<>();
        pertinents.forEach(e -> parEnjeu.getOrDefault(e.getId(), List.of()).forEach(l -> elements.put(l.id(), l.type())));
        long nus = pertinents.stream().filter(e -> parEnjeu.getOrDefault(e.getId(), List.of()).isEmpty()).count();
        long risques = elements.values().stream().filter(t -> t == TypeElementLie.RISQUE).count();
        return new TableauDirectionDto.Risques(true, risques, elements.size() - risques, Texte.part(nus, pertinents.size()));
    }

    private TableauDirectionDto.Surveillance surveillance(List<Enjeu> pertinents, LocalDate jour) {
        List<Enjeu> surveilles = pertinents.stream().filter(e -> e.getDateProchaineRevue() != null).toList();
        long aJour = surveilles.stream().filter(e -> !e.getDateProchaineRevue().isBefore(jour)).count();
        long recents = releves.countByEnjeuIdInAndDateReleveGreaterThanEqual(pertinents.stream().map(Enjeu::getId).toList(),
                jour.minusDays(JOURS_DE_RELEVES));
        return new TableauDirectionDto.Surveillance(Texte.part(aJour, surveilles.size()), recents);
    }

    /** La couverture du §4.1 : quatre exigences, tenues ou non. */
    private TableauDirectionDto.Conformite conformite(UUID directionId, List<Enjeu> actifs, List<Enjeu> pertinents, LocalDate jour) {
        boolean declare = climat.active(directionId).isPresent();
        boolean justifies = pertinents.stream().allMatch(e -> e.getJustification() != null);
        boolean surveilles = pertinents.stream().allMatch(e -> e.getSurveillantId() != null && e.getModalitesSurveillance() != null
                && e.getFrequenceMois() != null);
        long retards = actifs.stream().filter(e -> e.getDateProchaineRevue() != null
                && e.getDateProchaineRevue().isBefore(jour.minusDays(RETARD_IMPORTANT))).count();
        long tenues = Stream.of(declare, justifies, surveilles, retards == 0).filter(Boolean::booleanValue).count();
        return new TableauDirectionDto.Conformite(declare, justifies, surveilles, retards, (int) (100 * tenues / 4));
    }

    TableauDirectionDto.Actions actions(UUID directionId, Set<UUID> connus, LocalDate jour) {
        List<ActionEnjeu> comptees = actions.findAllByDirectionIdAndStatutNotIn(directionId, NON_COMPTEES).stream()
                .filter(a -> connus.contains(a.getEnjeuId())).toList();
        long soldees = comptees.stream().filter(a -> a.getStatut() == StatutAction.SOLDEE).count();
        return new TableauDirectionDto.Actions(comptees.size(), soldees, Texte.part(soldees, comptees.size()),
                comptees.stream().filter(a -> a.enRetard(jour)).count(), somme(comptees, ActionEnjeu::getBudgetEstime),
                somme(comptees, ActionEnjeu::getBudgetConsomme));
    }

    private static BigDecimal somme(List<ActionEnjeu> comptees, Function<ActionEnjeu, BigDecimal> montant) {
        return comptees.stream().map(montant).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private TableauDirectionDto.Efficacite efficacite(UUID directionId, Set<UUID> connus, LocalDate jour) {
        List<EvaluationEfficacite> faites = evaluations.findAllByDirectionIdAndCreatedAtGreaterThanEqualOrderByCreatedAt(
                        directionId, jour.minusMonths(MOIS_OBSERVES).atStartOfDay()).stream()
                .filter(e -> connus.contains(e.getEnjeuId())).toList();
        long efficaces = faites.stream().filter(e -> e.getResultat() == ResultatEfficacite.EFFICACE).count();
        return new TableauDirectionDto.Efficacite(faites.size(), efficaces, Texte.part(efficaces, faites.size()));
    }
}
