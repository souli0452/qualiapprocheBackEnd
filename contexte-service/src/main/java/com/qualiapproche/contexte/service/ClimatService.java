package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.dto.AxeSaisie;
import com.qualiapproche.contexte.dto.ClimatDto;
import com.qualiapproche.contexte.dto.ClimatSaisie;
import com.qualiapproche.contexte.dto.DeclarationClimatDto;
import com.qualiapproche.contexte.dto.ExempleClimatDto;
import com.qualiapproche.contexte.entities.AxeExamine;
import com.qualiapproche.contexte.entities.DeclarationClimat;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.LienClimat;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.AxeClimat;
import com.qualiapproche.contexte.enumeration.CibleClimat;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StatutClimat;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.DeclarationClimatRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La déclaration sur le changement climatique : préparée par le responsable qualité, validée par la
 * direction, réexaminée tous les deux ans au plus (UC-ENJ-07, RG-ENJ-080 à 083).
 *
 * <p>Deux gestes suffisent, soumettre et valider : elle se passe du moteur de circuits.</p>
 */
@Service
@RequiredArgsConstructor
public class ClimatService {

    static final int AXES_MIN = 4;
    static final int JUSTIFICATION_MIN = 100;
    static final int REEXAMEN_MOIS_MAX = 24;

    private static final String ENTITE = "DeclarationClimat";
    private static final String RESSOURCE = "EVALUATION_CLIMAT";
    private static final int TEXTE_MAX = 4000;
    private static final int COMMENTAIRE_MAX = 1000;
    private static final int LIBELLE_MAX = 500;
    private static final int JOURS_ENTRE_ALERTES = 30;
    private static final Set<StatutClimat> EN_COURS = Set.of(StatutClimat.BROUILLON, StatutClimat.SOUMISE);
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final DeclarationClimatRepository depot;
    private final EnjeuRepository enjeux;
    private final AccesAuxEnjeux acces;
    private final Organisme organisme;
    private final LiensAvecLesRisques risques;
    private final Numerotation numerotation;
    private final CourrielsDuContexte courriels;
    private final Journal journal;
    private final PermissionChecker perm;

    @Transactional(readOnly = true)
    public ClimatDto lire() {
        UUID directionId = DirectionCourante.exiger();
        DeclarationClimat active = active(directionId).orElse(null);
        DeclarationClimat enCours = depot.findFirstByDirectionIdAndStatutIn(directionId, EN_COURS).orElse(null);
        return new ClimatDto(active == null ? null : versDto(active), enCours == null ? null : versDto(enCours),
                active != null && !active.getDateReexamen().isAfter(LocalDate.now()), active != null && sansEnjeu(active),
                (enCours == null || enCours.getStatut() == StatutClimat.BROUILLON) && perm.detient(PermissionsEnjeux.SOUMISSION),
                enCours != null && enCours.getStatut() == StatutClimat.SOUMISE && perm.detient(PermissionsEnjeux.ARBITRAGE));
    }

    /** La déclaration en vigueur dans une direction, s'il y en a une. */
    @Transactional(readOnly = true)
    public Optional<DeclarationClimat> active(UUID directionId) {
        return depot.findFirstByDirectionIdAndStatutIn(directionId, Set.of(StatutClimat.ACTIVE));
    }

    /** Toutes les déclarations de la direction, la dernière d'abord : les archivées restent des preuves. */
    @Transactional(readOnly = true)
    public List<DeclarationClimatDto> historique() {
        return depot.findAllByDirectionIdOrderByCreatedAtDesc(DirectionCourante.exiger()).stream().map(ClimatService::versDto).toList();
    }

    @Transactional(readOnly = true)
    public DeclarationClimatDto detail(UUID id) {
        return versDto(exiger(id));
    }

    public List<ExempleClimatDto> exemples() {
        return ExemplesClimat.TOUS;
    }

    /** Enregistre le brouillon, et le crée s'il n'y en a pas. La déclaration en vigueur, elle, ne change pas. */
    @Transactional
    public DeclarationClimatDto enregistrer(ClimatSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        DeclarationClimat d = depot.findFirstByDirectionIdAndStatutIn(directionId, EN_COURS).orElse(null);
        if (d != null && d.getStatut() == StatutClimat.SOUMISE) {
            throw Saisie.conflit("La déclaration " + d.getReference() + " est devant la direction : elle ne se modifie plus.");
        }
        boolean nouvelle = d == null;
        if (nouvelle) {
            d = new DeclarationClimat();
            d.setDirectionId(directionId);
            d.setStatut(StatutClimat.BROUILLON);
        }
        recopier(saisie, d);
        if (nouvelle) {
            d.setReference(numerotation.climat(directionId));
        }
        DeclarationClimat enregistree = depot.save(d);
        journal.action(objet(enregistree), nouvelle ? ActionJournal.CREATION : ActionJournal.MODIFICATION, "decision", null,
                enregistree.getDecision() == null ? "Non déterminé" : enregistree.getDecision().libelle());
        return versDto(enregistree);
    }

    @Transactional
    public DeclarationClimatDto soumettre(UUID id) {
        DeclarationClimat d = exigerEnEtat(id, StatutClimat.BROUILLON, "Seul un brouillon se soumet à la direction.");
        exigerComplete(d);
        d.setStatut(StatutClimat.SOUMISE);
        d.setMotifRetour(null);
        DeclarationClimat soumise = depot.save(d);
        journal.action(objet(soumise), ActionJournal.DECISION, "statut", StatutClimat.BROUILLON, StatutClimat.SOUMISE);
        annoncer("climatAValider", soumise, "DIRECTION", null);
        return versDto(soumise);
    }

    /** La direction valide : la déclaration entre en vigueur, la précédente est archivée. */
    @Transactional
    public DeclarationClimatDto valider(UUID id) {
        DeclarationClimat d = exigerEnEtat(id, StatutClimat.SOUMISE, "Seule une déclaration soumise se valide.");
        exigerComplete(d);
        active(d.getDirectionId()).ifPresent(precedente -> {
            precedente.setStatut(StatutClimat.ARCHIVEE);
            // Écrite avant la nouvelle : la base n'admet qu'une déclaration en vigueur.
            depot.saveAndFlush(precedente);
            journal.action(objet(precedente), ActionJournal.ARCHIVAGE, "statut", StatutClimat.ACTIVE, "Remplacée par " + d.getReference());
        });
        d.setStatut(StatutClimat.ACTIVE);
        d.setDateDecision(LocalDate.now());
        d.setValideurId(SecurityUtils.getAuteurId());
        d.setValideurNom(SecurityUtils.getAuteurNom());
        DeclarationClimat active = depot.saveAndFlush(d);
        journal.action(objet(active), ActionJournal.DECISION, "statut", StatutClimat.SOUMISE, StatutClimat.ACTIVE);
        annoncer("climatValidee", active, "@DECLARANT,RESPONSABLE_QUALITE", null);
        return versDto(active);
    }

    @Transactional
    public DeclarationClimatDto retourner(UUID id, String motif) {
        DeclarationClimat d = exigerEnEtat(id, StatutClimat.SOUMISE, "Seule une déclaration soumise se retourne.");
        d.setMotifRetour(Saisie.obligatoire(motif, TEXTE_MAX, "Le motif du retour"));
        d.setStatut(StatutClimat.BROUILLON);
        DeclarationClimat retournee = depot.save(d);
        journal.action(objet(retournee), ActionJournal.DECISION, "statut", StatutClimat.SOUMISE,
                StatutClimat.BROUILLON + " — " + retournee.getMotifRetour());
        annoncer("climatRetournee", retournee, "@DECLARANT", retournee.getMotifRetour());
        return versDto(retournee);
    }

    @Transactional(readOnly = true)
    public List<UUID> actives() {
        return depot.findAllByStatut(StatutClimat.ACTIVE).stream().map(DeclarationClimat::getId).toList();
    }

    /** Rappelle un réexamen échu et signale un climat pertinent sans enjeu lié, une fois par mois tant que cela dure. */
    @Transactional
    public void controler(UUID id, LocalDate jour) {
        DeclarationClimat d = depot.findById(id).filter(x -> x.getStatut() == StatutClimat.ACTIVE).orElse(null);
        if (d == null) {
            return;
        }
        boolean enPreparation = depot.findFirstByDirectionIdAndStatutIn(d.getDirectionId(), EN_COURS).isPresent();
        if (!d.getDateReexamen().isAfter(jour) && !enPreparation && aRedire(d.getRappelReexamen(), jour)) {
            annoncer("climatAReexaminer", d, "RESPONSABLE_QUALITE", null);
            d.setRappelReexamen(jour);
        }
        if (sansEnjeu(d) && aRedire(d.getAlerteCoherence(), jour)) {
            annoncer("climatSansEnjeu", d, "RESPONSABLE_QUALITE", null);
            d.setAlerteCoherence(jour);
        }
        depot.save(d);
    }

    private static boolean aRedire(LocalDate dernier, LocalDate jour) {
        return dernier == null || !dernier.plusDays(JOURS_ENTRE_ALERTES).isAfter(jour);
    }

    /** Pertinent, sans qu'aucun enjeu validé et pertinent n'en découle (RG-ENJ-082). */
    private boolean sansEnjeu(DeclarationClimat d) {
        return d.getDecision() == NiveauPertinence.PERTINENT
                && !enjeux.existsByDirectionIdAndLieClimatTrueAndArchiveFalseAndNiveauPertinenceAndDateDerniereRevueIsNotNull(
                        d.getDirectionId(), NiveauPertinence.PERTINENT);
    }

    private void recopier(ClimatSaisie s, DeclarationClimat d) {
        List<AxeSaisie> saisis = s.axes() == null ? List.of() : s.axes();
        Set<AxeClimat> vus = new HashSet<>();
        List<AxeExamine> examines = new ArrayList<>();
        for (AxeSaisie axe : saisis) {
            if (axe.axe() == null || axe.conclusion() == null) {
                throw Saisie.refus("Chaque axe examiné porte une conclusion.");
            }
            if (!vus.add(axe.axe())) {
                throw Saisie.refus("L'axe « " + axe.axe().libelle() + " » apparaît deux fois.");
            }
            examines.add(new AxeExamine(axe.axe(), axe.conclusion(), Saisie.borne(axe.commentaire(), COMMENTAIRE_MAX, "Le commentaire d'un axe")));
        }
        d.setDecision(s.decision());
        d.setJustification(Saisie.borne(s.justification(), TEXTE_MAX, "La justification"));
        d.setConsequences(Saisie.borne(s.consequences(), TEXTE_MAX, "Les conséquences"));
        d.setSurveillance(Saisie.borne(s.surveillance(), TEXTE_MAX, "Les modalités de surveillance"));
        d.setDateReexamen(s.dateReexamen());
        Map<UUID, LienClimat> cites = d.getLiens().stream().collect(Collectors.toMap(LienClimat::cibleId, Function.identity(), (a, b) -> a));
        Set<LienClimat> liens = new LinkedHashSet<>();
        citer(liens, cites, CibleClimat.PROCESSUS, s.processusIds(), id -> organisme.exigerProcessus(id).libelle());
        citer(liens, cites, CibleClimat.ENJEU, s.enjeuIds(), id -> {
            Enjeu e = acces.exiger(id);
            return e.getReference() + " — " + (e.isConfidentiel() ? "enjeu confidentiel" : e.getIntitule());
        });
        UUID directionId = d.getDirectionId();
        citer(liens, cites, CibleClimat.RISQUE, s.risqueIds(), id -> risques.exigerElement(TypeElementLie.RISQUE, id, directionId));
        citer(liens, cites, CibleClimat.OPPORTUNITE, s.opportuniteIds(),
                id -> risques.exigerElement(TypeElementLie.OPPORTUNITE, id, directionId));
        accorder(d.getAxes(), examines);
        accorder(d.getLiens(), liens);
    }

    /** Seuls les éléments nouveaux se vérifient auprès de leur module. */
    private static void citer(Set<LienClimat> liens, Map<UUID, LienClimat> deja, CibleClimat type, Set<UUID> ids,
                              Function<UUID, String> libelle) {
        for (UUID id : ids == null ? Set.<UUID>of() : ids) {
            LienClimat connu = deja.get(id);
            String texte = connu != null && connu.type() == type ? connu.libelle() : libelle.apply(id);
            liens.add(new LienClimat(type, id, texte != null && texte.length() > LIBELLE_MAX ? texte.substring(0, LIBELLE_MAX) : texte));
        }
    }

    private static <T> void accorder(Set<T> portes, Collection<T> choisis) {
        portes.retainAll(choisis);
        portes.addAll(choisis);
    }

    static List<String> manquants(DeclarationClimat d, LocalDate jour) {
        List<String> manquants = new ArrayList<>();
        if (d.getAxes().size() < AXES_MIN) {
            manquants.add("Au moins " + AXES_MIN + " axes examinés sur " + AxeClimat.values().length);
        }
        if (d.getDecision() == null) {
            manquants.add("Décision : pertinent ou non pertinent");
        }
        if (d.getJustification() == null || d.getJustification().length() < JUSTIFICATION_MIN) {
            manquants.add("Justification (" + JUSTIFICATION_MIN + " caractères au moins)");
        }
        if (d.getDateReexamen() == null || !d.getDateReexamen().isAfter(jour)
                || d.getDateReexamen().isAfter(jour.plusMonths(REEXAMEN_MOIS_MAX))) {
            manquants.add("Date de réexamen à venir, dans " + REEXAMEN_MOIS_MAX + " mois au plus");
        }
        if (d.getDecision() == NiveauPertinence.PERTINENT) {
            if (d.getConsequences() == null) {
                manquants.add("Conséquences pour l'organisme");
            }
            if (d.getSurveillance() == null) {
                manquants.add("Modalités de surveillance");
            }
            if (d.getLiens().stream().noneMatch(l -> l.type() == CibleClimat.PROCESSUS)) {
                manquants.add("Au moins un processus concerné");
            }
        }
        return manquants;
    }

    private static void exigerComplete(DeclarationClimat d) {
        List<String> manquants = manquants(d, LocalDate.now());
        if (!manquants.isEmpty()) {
            throw Saisie.refus("La déclaration est incomplète. Il manque : " + String.join(", ", manquants) + ".");
        }
    }

    private DeclarationClimat exiger(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id).filter(d -> directionId.equals(d.getDirectionId()))
                .orElseThrow(() -> Saisie.introuvable("Aucune déclaration ne porte cet identifiant : " + id));
    }

    private DeclarationClimat exigerEnEtat(UUID id, StatutClimat attendu, String refus) {
        DeclarationClimat d = exiger(id);
        if (d.getStatut() != attendu) {
            throw Saisie.conflit(refus + " Celle-ci est « " + d.getStatut().libelle() + " ».");
        }
        return d;
    }

    private void annoncer(String modele, DeclarationClimat d, String destinataires, String observation) {
        Map<String, String> valeurs = new HashMap<>();
        valeurs.put("reference", d.getReference());
        valeurs.put("pertinence", d.getDecision().libelle());
        valeurs.put("justification", d.getJustification());
        valeurs.put("dateReexamen", d.getDateReexamen() == null ? null : d.getDateReexamen().format(JOUR));
        valeurs.put("observation", observation);
        valeurs.put("declarantId", d.getCreatedById());
        courriels.demander(modele, RESSOURCE, d.getId(), destinataires, d.getDirectionId(), valeurs);
    }

    private static DeclarationClimatDto versDto(DeclarationClimat d) {
        return DeclarationClimatDto.de(d, EN_COURS.contains(d.getStatut()) ? manquants(d, LocalDate.now()) : List.of());
    }

    private static Journal.Objet objet(DeclarationClimat d) {
        return new Journal.Objet(ENTITE, d.getId(), d.getReference(), d.getDirectionId());
    }
}
