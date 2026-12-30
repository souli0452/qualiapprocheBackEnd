package com.qualiapproche.contexte.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.contexte.dto.ContenuSynthese;
import com.qualiapproche.contexte.dto.ElementLieDto;
import com.qualiapproche.contexte.dto.EnjeuResumeDto;
import com.qualiapproche.contexte.dto.FichierExporte;
import com.qualiapproche.contexte.dto.SyntheseDto;
import com.qualiapproche.contexte.dto.SyntheseResumeDto;
import com.qualiapproche.contexte.dto.SyntheseSaisie;
import com.qualiapproche.contexte.dto.TableauDirectionDto;
import com.qualiapproche.contexte.entities.DeclarationClimat;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.LigneDeJournal;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.entities.Synthese;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.FormatExport;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.EvaluationEfficaciteRepository;
import com.qualiapproche.contexte.repository.JournalRepository;
import com.qualiapproche.contexte.repository.SyntheseRepository;
import com.qualiapproche.contexte.repository.SyntheseSpecification;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Les synthèses des enjeux pour la revue de direction : un aperçu, puis un instantané qui ne change plus (UC-ENJ-12). */
@Service
@RequiredArgsConstructor
public class SyntheseService {

    private static final String ENTITE = "Synthese";
    private static final String RESSOURCE = "SYNTHESE_ENJEUX";
    private static final int COMMENTAIRE_MAX = 4000;
    private static final Map<String, String> OBJETS = Map.of("pertinence", "Pertinence", "priorite", "Priorité");

    private final SyntheseRepository depot;
    private final EnjeuRepository enjeux;
    private final JournalRepository lignes;
    private final EvaluationEfficaciteRepository evaluations;
    private final TableauDeBordService tableaux;
    private final ClimatService climat;
    private final LiensAvecLesRisques liens;
    private final Numerotation numerotation;
    private final MiseEnPage miseEnPage;
    private final CourrielsDuContexte courriels;
    private final Journal journal;
    private final ObjectMapper json;

    @Transactional(readOnly = true)
    public Page<SyntheseResumeDto> liste(Pageable pageable) {
        return depot.findAll(SyntheseSpecification.deLaDirection(DirectionCourante.exiger()),
                        Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(SyntheseResumeDto::de);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la date descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("reference", "periodeDebut", "periodeFin", "createdAt");

    @Transactional(readOnly = true)
    public SyntheseDto lire(UUID id) {
        Synthese s = exiger(id);
        return new SyntheseDto(SyntheseResumeDto.de(s), relire(s));
    }

    /** Ce que dirait la synthèse si on la figeait maintenant. */
    @Transactional(readOnly = true)
    public ContenuSynthese apercu(SyntheseSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        LocalDate fin = saisie.periodeFin() == null ? LocalDate.now() : saisie.periodeFin();
        LocalDate debut = saisie.periodeDebut() != null ? saisie.periodeDebut()
                : depot.findFirstByDirectionIdOrderByPeriodeFinDesc(directionId).map(Synthese::getPeriodeFin)
                        .filter(precedente -> !precedente.isAfter(fin)).orElse(fin.minusMonths(TableauDeBordService.MOIS_OBSERVES));
        if (fin.isAfter(LocalDate.now()) || debut.isAfter(fin)) {
            throw Saisie.refus("La période se termine au plus tard aujourd'hui, et après avoir commencé.");
        }
        return composer(directionId, debut, fin).commentee(Saisie.borne(saisie.commentaire(), COMMENTAIRE_MAX, "Le commentaire"));
    }

    @Transactional
    public SyntheseDto figer(SyntheseSaisie saisie) {
        ContenuSynthese contenu = apercu(saisie);
        if (!contenu.risquesDisponibles()) {
            throw new BusinessException(LiensAvecLesRisques.INDISPONIBLE + " Une synthèse figée ne se corrige plus : réessayez quand il répondra.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        UUID directionId = DirectionCourante.exiger();
        Synthese s = new Synthese();
        s.setDirectionId(directionId);
        s.setPeriodeDebut(contenu.du());
        s.setPeriodeFin(contenu.au());
        s.setCommentaire(contenu.commentaire());
        s.setContenu(ecrire(contenu));
        s.setReference(numerotation.synthese(directionId));
        Synthese figee = depot.save(s);
        journal.action(objet(figee), ActionJournal.SYNTHESE, null, null, periode(contenu));
        Map<String, String> valeurs = new HashMap<>();
        valeurs.put("reference", figee.getReference());
        valeurs.put("intitule", periode(contenu));
        valeurs.put("createur", figee.getCurrentUserfullName());
        courriels.demander("enjeuSyntheseDeDirection", RESSOURCE, figee.getId(), "DIRECTION,RESPONSABLE_QUALITE", directionId, valeurs);
        return new SyntheseDto(SyntheseResumeDto.de(figee), contenu);
    }

    /** Le document, rendu de l'instantané et non du registre. */
    @Transactional
    public FichierExporte fichier(UUID id, FormatExport format) {
        if (format == FormatExport.XLSX) {
            throw Saisie.refus("Une synthèse se télécharge en PDF ou en Word.");
        }
        Synthese s = exiger(id);
        journal.action(objet(s), ActionJournal.EXPORT, null, null, format);
        return miseEnPage.rendre(DocumentsDesEnjeux.synthese(s, relire(s), miseEnPage.enTete(s.getDirectionId())), format,
                s.getReference(), false);
    }

    private ContenuSynthese composer(UUID directionId, LocalDate du, LocalDate au) {
        LocalDate jour = LocalDate.now();
        List<Enjeu> tous = enjeux.findAllByDirectionIdAndStatutNot(directionId, StatutEnjeu.REJETE);
        Map<UUID, Enjeu> parId = tous.stream().collect(Collectors.toMap(Enjeu::getId, Function.identity()));
        Map<UUID, Revue> enCours = tableaux.revuesEnCours(directionId);
        List<LigneDeJournal> actes = lignes.findAllByDirectionIdAndEntiteTypeAndChampInAndCreatedAtGreaterThanEqualOrderByCreatedAt(
                        directionId, EnjeuService.ENTITE, Set.of("pertinence", "priorite", "archive"), du.atStartOfDay()).stream()
                .filter(l -> parId.containsKey(l.getEntiteId()) && !l.getCreatedAt().toLocalDate().isAfter(au)).toList();
        List<ContenuSynthese.Ligne> nouveaux = actes.stream()
                .filter(l -> "pertinence".equals(l.getChamp()) && l.getAncienneValeur() == null)
                .map(l -> ligne(parId.get(l.getEntiteId()), enCours, l.getCreatedAt().toLocalDate(), null)).toList();
        List<ContenuSynthese.Changement> changements = actes.stream()
                .filter(l -> OBJETS.containsKey(l.getChamp()) && l.getAncienneValeur() != null)
                .map(l -> new ContenuSynthese.Changement(l.getEntiteCode(), intitule(parId.get(l.getEntiteId())), OBJETS.get(l.getChamp()),
                        libelle(l.getChamp(), l.getAncienneValeur()), libelle(l.getChamp(), l.getNouvelleValeur()),
                        l.getCreatedAt().toLocalDate())).toList();
        // Réactivé depuis, un enjeu n'est plus à annoncer comme archivé.
        List<ContenuSynthese.Ligne> archives = actes.stream()
                .filter(l -> TableauDeBordService.archivage(l) && parId.get(l.getEntiteId()).isArchive())
                .map(l -> ligne(parId.get(l.getEntiteId()), enCours, l.getCreatedAt().toLocalDate(),
                        parId.get(l.getEntiteId()).isConfidentiel() ? null : l.getNouvelleValeur())).toList();
        List<Enjeu> actifs = tous.stream().filter(e -> !e.isArchive()).toList();
        Optional<Map<UUID, List<ElementLieDto>>> connus = liens.parEnjeu(directionId);
        Map<UUID, List<ElementLieDto>> elements = connus.orElse(Map.of());
        return new ContenuSynthese(du, au, nouveaux, changements, archives,
                actifs.stream().filter(EnjeuResumeDto::enRetard).map(e -> ligne(e, enCours, e.getDateProchaineRevue(), null)).toList(),
                climat.active(directionId).map(SyntheseService::climat).orElse(null),
                actifs.stream().filter(e -> TableauDeBordService.niveau(e, enCours) == NiveauPertinence.PERTINENT
                                && TableauDeBordService.priorite(e, enCours) == Priorite.HAUTE)
                        .map(e -> new ContenuSynthese.Prioritaire(e.getReference(), intitule(e), e.getStatut().libelle(), e.getResponsableNom(),
                                elements.getOrDefault(e.getId(), List.of()).stream().map(SyntheseService::element).toList())).toList(),
                connus.isPresent(), plans(directionId, parId, du, au, jour), null);
    }

    private ContenuSynthese.Plans plans(UUID directionId, Map<UUID, Enjeu> parId, LocalDate du, LocalDate au, LocalDate jour) {
        TableauDirectionDto.Actions actions = tableaux.actions(directionId, parId.keySet(), jour);
        return new ContenuSynthese.Plans(actions.total(), actions.soldees(), actions.enRetard(), actions.budgetEstime(), actions.budgetConsomme(),
                evaluations.findAllByDirectionIdAndCreatedAtGreaterThanEqualOrderByCreatedAt(directionId, du.atStartOfDay()).stream()
                        .filter(e -> parId.containsKey(e.getEnjeuId()) && !e.getCreatedAt().toLocalDate().isAfter(au))
                        .map(e -> new ContenuSynthese.Efficacite(parId.get(e.getEnjeuId()).getReference(), e.getResultat().libelle(),
                                parId.get(e.getEnjeuId()).isConfidentiel() ? null : e.getConstat(), e.getCreatedAt().toLocalDate())).toList());
    }

    private static ContenuSynthese.Ligne ligne(Enjeu e, Map<UUID, Revue> enCours, LocalDate date, String detail) {
        NiveauPertinence niveau = TableauDeBordService.niveau(e, enCours);
        Priorite priorite = TableauDeBordService.priorite(e, enCours);
        return new ContenuSynthese.Ligne(e.getReference(), intitule(e), e.getType().libelle(), niveau == null ? null : niveau.libelle(),
                priorite == null ? null : priorite.libelle(), date, detail);
    }

    private static ContenuSynthese.Climat climat(DeclarationClimat d) {
        return new ContenuSynthese.Climat(d.getReference(), d.getDecision().libelle(), d.getJustification(),
                d.getDateDecision(), d.getDateReexamen());
    }

    private static String element(ElementLieDto l) {
        return l.reference() + " — " + l.intitule() + (l.niveau() == null ? "" : " (" + l.niveau() + ")");
    }

    private static String intitule(Enjeu e) {
        return e.isConfidentiel() ? "Enjeu confidentiel" : e.getIntitule();
    }

    private static String libelle(String champ, String valeur) {
        if (valeur == null) {
            return "—";
        }
        return "pertinence".equals(champ) ? NiveauPertinence.valueOf(valeur).libelle() : Priorite.valueOf(valeur).libelle();
    }

    private static String periode(ContenuSynthese c) {
        return "Période du " + Texte.de(c.du()) + " au " + Texte.de(c.au());
    }

    private String ecrire(ContenuSynthese contenu) {
        try {
            return json.writeValueAsString(contenu);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Synthèse non enregistrable", e);
        }
    }

    private ContenuSynthese relire(Synthese s) {
        try {
            return json.readValue(s.getContenu(), ContenuSynthese.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("La synthèse " + s.getReference() + " est illisible", e);
        }
    }

    private Synthese exiger(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id).filter(s -> directionId.equals(s.getDirectionId()))
                .orElseThrow(() -> Saisie.introuvable("Aucune synthèse ne porte cet identifiant : " + id));
    }

    private static Journal.Objet objet(Synthese s) {
        return new Journal.Objet(ENTITE, s.getId(), s.getReference(), s.getDirectionId());
    }
}
