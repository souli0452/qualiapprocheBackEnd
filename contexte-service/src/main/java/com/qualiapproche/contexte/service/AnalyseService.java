package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.contexte.dto.AnalyseDto;
import com.qualiapproche.contexte.dto.AnalyseResumeDto;
import com.qualiapproche.contexte.dto.AnalyseSaisie;
import com.qualiapproche.contexte.dto.CaseDto;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.EnjeuSaisie;
import com.qualiapproche.contexte.dto.FacteurDto;
import com.qualiapproche.contexte.dto.FacteurSaisie;
import com.qualiapproche.contexte.dto.PromotionSaisie;
import com.qualiapproche.contexte.entities.Analyse;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Facteur;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.Dimension;
import com.qualiapproche.contexte.enumeration.MethodeAnalyse;
import com.qualiapproche.contexte.enumeration.MethodeIdentification;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutAnalyse;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.AnalyseRepository;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.FacteurRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Les analyses SWOT et PESTEL, et le passage de leurs facteurs au registre des enjeux. */
@Service
@RequiredArgsConstructor
public class AnalyseService {

    private static final int TITRE_MAX = 200;
    private static final int TEXTE_MAX = 5000;
    private static final int NIVEAU_MAX = 3;

    private final AnalyseRepository depot;
    private final FacteurRepository facteurs;
    private final EnjeuRepository enjeux;
    private final EnjeuService registre;
    private final AccesAuxEnjeux acces;
    private final CategorieRepository categories;
    private final ParametrageService parametrage;
    private final Numerotation numerotation;
    private final Journal journal;

    @Transactional(readOnly = true)
    public Page<AnalyseResumeDto> lister(MethodeAnalyse methode, StatutAnalyse statut, String texte, Pageable page) {
        return depot.findAll(Filtres.tous(Filtres.deLaDirection(DirectionCourante.exiger()), Filtres.egal("methode", methode),
                        Filtres.egal("statut", statut), Filtres.contient(List.of("reference", "titre"), texte)),
                Filtres.ordonnee(page, Sort.by(Sort.Direction.DESC, "reference"))).map(AnalyseResumeDto::de);
    }

    @Transactional(readOnly = true)
    public AnalyseDto lire(UUID id) {
        return versDto(exiger(id));
    }

    @Transactional
    public AnalyseDto creer(AnalyseSaisie saisie) {
        if (saisie.methode() == null) {
            throw Saisie.refus("Choisissez la grille : SWOT ou PESTEL.");
        }
        Analyse analyse = nouvelle(saisie.methode());
        recopier(saisie, analyse);
        Analyse creee = depot.save(analyse);
        journal.action(objet(creee), ActionJournal.CREATION, null, null, creee.getTitre());
        return versDto(creee);
    }

    @Transactional
    public AnalyseDto modifier(UUID id, AnalyseSaisie saisie) {
        Analyse analyse = exigerModifiable(id);
        if (saisie.methode() != null && saisie.methode() != analyse.getMethode()) {
            throw Saisie.conflit("La grille d'une analyse ne se change pas : créez-en une autre.");
        }
        Map<String, Object> avant = releve(analyse);
        recopier(saisie, analyse);
        Analyse modifiee = depot.save(analyse);
        journal.modifications(objet(modifiee), avant, releve(modifiee));
        return versDto(modifiee);
    }

    /** Supprime une analyse dont aucun facteur n'a nourri le registre ; sinon le lien se perdrait. */
    @Transactional
    public void supprimer(UUID id) {
        Analyse analyse = exigerModifiable(id);
        if (facteurs.findAllByAnalyseIdOrderByCode(id).stream().anyMatch(f -> f.getEnjeuId() != null)) {
            throw Saisie.conflit("Des enjeux sont issus de cette analyse : elle ne peut pas être supprimée.");
        }
        journal.action(objet(analyse), ActionJournal.SUPPRESSION, null, analyse.getTitre(), null);
        facteurs.deleteAllByAnalyseId(id);
        depot.delete(analyse);
    }

    @Transactional
    public AnalyseDto ajouterFacteur(UUID id, FacteurSaisie saisie) {
        Analyse analyse = exigerModifiable(id);
        Facteur facteur = new Facteur();
        facteur.setDirectionId(analyse.getDirectionId());
        facteur.setAnalyseId(id);
        recopier(saisie, facteur, analyse);
        Facteur ajoute = facteurs.save(facteur);
        if (analyse.getStatut() == StatutAnalyse.BROUILLON) {
            analyse.setStatut(StatutAnalyse.EN_COURS);
            depot.save(analyse);
        }
        journal.action(objet(analyse), ActionJournal.CREATION, "facteur", null, ajoute.getCode() + " " + ajoute.getLibelle());
        return versDto(analyse);
    }

    /** Corrige un facteur ou le change de case, où il prend un nouveau rang. */
    @Transactional
    public AnalyseDto modifierFacteur(UUID id, UUID facteurId, FacteurSaisie saisie) {
        Analyse analyse = exigerModifiable(id);
        Facteur facteur = exigerLibre(id, facteurId);
        String avant = facteur.getCode() + " " + facteur.getLibelle();
        recopier(saisie, facteur, analyse);
        Facteur modifie = facteurs.save(facteur);
        journal.action(objet(analyse), ActionJournal.MODIFICATION, "facteur", avant, modifie.getCode() + " " + modifie.getLibelle());
        return versDto(analyse);
    }

    @Transactional
    public AnalyseDto supprimerFacteur(UUID id, UUID facteurId) {
        Analyse analyse = exigerModifiable(id);
        Facteur facteur = exigerLibre(id, facteurId);
        journal.action(objet(analyse), ActionJournal.SUPPRESSION, "facteur", facteur.getCode() + " " + facteur.getLibelle(), null);
        facteurs.delete(facteur);
        facteurs.flush();
        return versDto(analyse);
    }

    /** Crée un enjeu au brouillon à partir d'un facteur, sans rien ressaisir (RG-ENJ-030). */
    @Transactional
    public EnjeuDto promouvoir(UUID id, UUID facteurId, PromotionSaisie saisie) {
        Analyse analyse = exigerModifiable(id);
        Facteur facteur = exigerLibre(id, facteurId);
        PromotionSaisie s = saisie != null ? saisie : new PromotionSaisie(null, null, null, null, null, null, null, null);
        TypeEnjeu propose = facteur.getDimension().type();
        TypeEnjeu type = s.type() != null ? s.type() : propose;
        String justification = Saisie.texte(s.justificationType());
        if (type != propose && justification == null) {
            throw Saisie.refus("« " + facteur.getDimension().libelle() + " » propose un enjeu de type "
                    + propose.libelle().toLowerCase(Locale.ROOT) + " : justifiez que vous en reteniez un autre.");
        }
        String intitule = Saisie.texte(s.intitule()) != null ? s.intitule() : facteur.getLibelle();
        String description = Saisie.texte(s.description()) != null ? s.description() : facteur.getDescription();
        SensInfluence sens = s.sens() != null ? s.sens() : facteur.getSens();
        UUID categorieId = s.categorieId() != null ? s.categorieId() : categorieProposee(facteur, type, analyse.getDirectionId());
        Enjeu enjeu = registre.enregistrerNouveau(new EnjeuSaisie(intitule, description, type, categorieId, null, sens,
                        OrigineEnjeu.ATELIER, null, analyse.getDateAnalyse(), facteur.getHorizon(), null, null, null,
                        s.confidentiel(), null, null, null, null, s.responsableId(), null, null, null),
                MethodeIdentification.valueOf(analyse.getMethode().name()));
        if (type != propose) {
            journal.action(new Journal.Objet("Enjeu", enjeu.getId(), enjeu.getReference(), enjeu.getDirectionId()),
                    ActionJournal.MODIFICATION, "type", propose, type + " — " + justification);
        }
        lier(analyse, facteur, enjeu);
        return registre.versDto(enjeu);
    }

    /** Relie un facteur à un enjeu déjà au registre : plusieurs facteurs peuvent nourrir le même (RG-ENJ-031). */
    @Transactional
    public AnalyseDto rattacher(UUID id, UUID facteurId, UUID enjeuId) {
        Analyse analyse = exigerModifiable(id);
        Facteur facteur = exigerLibre(id, facteurId);
        if (enjeuId == null) {
            throw Saisie.refus("Choisissez l'enjeu auquel rattacher ce facteur.");
        }
        Enjeu enjeu = acces.exiger(enjeuId);
        if (enjeu.isArchive() || enjeu.getStatut() == StatutEnjeu.REJETE) {
            throw Saisie.conflit("L'enjeu " + enjeu.getReference() + " est archivé ou rejeté : aucun facteur ne peut le rejoindre.");
        }
        lier(analyse, facteur, enjeu);
        return versDto(analyse);
    }

    /** Fige l'analyse : elle ne se modifie plus, mais se duplique (RG-ENJ-033). */
    @Transactional
    public AnalyseDto finaliser(UUID id) {
        Analyse analyse = exigerModifiable(id);
        if (facteurs.findAllByAnalyseIdOrderByCode(id).isEmpty()) {
            throw Saisie.conflit("Cette analyse ne porte aucun facteur : il n'y a rien à finaliser.");
        }
        StatutAnalyse avant = analyse.getStatut();
        analyse.setStatut(StatutAnalyse.FINALISEE);
        Analyse finalisee = depot.save(analyse);
        journal.action(objet(finalisee), ActionJournal.FINALISATION, "statut", avant, StatutAnalyse.FINALISEE);
        return versDto(finalisee);
    }

    /** Une nouvelle analyse avec les mêmes facteurs, libres de tout enjeu. */
    @Transactional
    public AnalyseDto dupliquer(UUID id) {
        Analyse origine = exiger(id);
        Analyse copie = nouvelle(origine.getMethode());
        copie.setTitre(origine.getTitre());
        copie.setPerimetre(origine.getPerimetre());
        copie.setParticipants(origine.getParticipants());
        copie.setDateAnalyse(LocalDate.now());
        List<Facteur> aCopier = facteurs.findAllByAnalyseIdOrderByCode(id);
        copie.setStatut(aCopier.isEmpty() ? StatutAnalyse.BROUILLON : StatutAnalyse.EN_COURS);
        Analyse creee = depot.save(copie);
        for (Facteur f : aCopier) {
            Facteur reprise = new Facteur();
            reprise.setDirectionId(creee.getDirectionId());
            reprise.setAnalyseId(creee.getId());
            reprise.setDimension(f.getDimension());
            reprise.setCode(f.getCode());
            reprise.setLibelle(f.getLibelle());
            reprise.setDescription(f.getDescription());
            reprise.setSens(f.getSens());
            reprise.setHorizon(f.getHorizon());
            reprise.setNiveau(f.getNiveau());
            facteurs.save(reprise);
        }
        journal.action(objet(creee), ActionJournal.CREATION, "origine", null, origine.getReference());
        return versDto(creee);
    }

    private Analyse nouvelle(MethodeAnalyse methode) {
        UUID directionId = DirectionCourante.exiger();
        Analyse analyse = new Analyse();
        analyse.setDirectionId(directionId);
        analyse.setMethode(methode);
        analyse.setStatut(StatutAnalyse.BROUILLON);
        analyse.setReference(numerotation.analyse(directionId));
        return analyse;
    }

    private Analyse exiger(UUID id) {
        return depot.findByIdAndDirectionId(id, DirectionCourante.exiger())
                .orElseThrow(() -> Saisie.introuvable("Aucune analyse ne porte cet identifiant : " + id));
    }

    private boolean modifiable(Analyse analyse) {
        return analyse.getStatut() != StatutAnalyse.FINALISEE
                && (acces.gere() || AccesAuxEnjeux.estLui(analyse.getCreatedById()));
    }

    private Analyse exigerModifiable(UUID id) {
        Analyse analyse = exiger(id);
        if (analyse.getStatut() == StatutAnalyse.FINALISEE) {
            throw Saisie.conflit("L'analyse " + analyse.getReference() + " est finalisée : dupliquez-la pour la reprendre.");
        }
        if (!modifiable(analyse)) {
            throw new BusinessException("Seul son auteur peut modifier cette analyse.", HttpStatus.FORBIDDEN);
        }
        return analyse;
    }

    private Facteur exigerLibre(UUID analyseId, UUID facteurId) {
        Facteur facteur = facteurs.findByIdAndAnalyseId(facteurId, analyseId)
                .orElseThrow(() -> Saisie.introuvable("Aucun facteur ne porte cet identifiant : " + facteurId));
        if (facteur.getEnjeuId() != null) {
            throw Saisie.conflit("Le facteur " + facteur.getCode() + " alimente déjà un enjeu : ce lien ne se modifie pas.");
        }
        return facteur;
    }

    private void lier(Analyse analyse, Facteur facteur, Enjeu enjeu) {
        facteur.setEnjeuId(enjeu.getId());
        facteurs.save(facteur);
        journal.action(objet(analyse), ActionJournal.MODIFICATION, "enjeu", null, facteur.getCode() + " → " + enjeu.getReference());
    }

    /** La catégorie livrée de la case PESTEL, si la direction l'a gardée et qu'elle classe ce type. */
    private UUID categorieProposee(Facteur facteur, TypeEnjeu type, UUID directionId) {
        String code = facteur.getDimension().categorie();
        if (code == null) {
            return null;
        }
        parametrage.reglages(directionId);
        return categories.findByDirectionIdAndCode(directionId, code)
                .filter(c -> c.isActif() && c.getParentId() == null && c.getTypeApplicable().classe(type))
                .map(Categorie::getId).orElse(null);
    }

    private static void recopier(AnalyseSaisie s, Analyse a) {
        a.setTitre(Saisie.obligatoire(s.titre(), TITRE_MAX, "Le titre de l'analyse"));
        a.setPerimetre(Saisie.borne(s.perimetre(), TEXTE_MAX, "Le périmètre"));
        a.setParticipants(Saisie.borne(s.participants(), TEXTE_MAX, "La liste des participants"));
        LocalDate date = s.dateAnalyse() != null ? s.dateAnalyse() : a.getDateAnalyse() != null ? a.getDateAnalyse() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) {
            throw Saisie.refus("La date de l'analyse ne peut pas être postérieure à aujourd'hui.");
        }
        a.setDateAnalyse(date);
    }

    private void recopier(FacteurSaisie s, Facteur f, Analyse analyse) {
        if (s.dimension() == null || s.dimension().methode() != analyse.getMethode()) {
            throw Saisie.refus("Placez le facteur dans une case de la grille " + analyse.getMethode().libelle() + ".");
        }
        if (s.niveau() != null && (s.niveau() < 1 || s.niveau() > NIVEAU_MAX)) {
            throw Saisie.refus("L'importance d'un facteur se note de 1 à 3.");
        }
        f.setLibelle(Saisie.obligatoire(s.libelle(), TITRE_MAX, "Le libellé du facteur"));
        f.setDescription(Saisie.borne(s.description(), TEXTE_MAX, "La description du facteur"));
        f.setSens(s.sens() != null ? s.sens() : s.dimension().sens());
        f.setHorizon(s.horizon());
        f.setNiveau(s.niveau());
        if (s.dimension() != f.getDimension()) {
            f.setCode(prochainCode(analyse.getId(), s.dimension()));
            f.setDimension(s.dimension());
        }
    }

    private String prochainCode(UUID analyseId, Dimension dimension) {
        int dernier = facteurs.findAllByAnalyseIdOrderByCode(analyseId).stream()
                .filter(f -> f.getDimension() == dimension)
                .mapToInt(f -> Integer.parseInt(f.getCode().substring(f.getCode().indexOf('-') + 1)))
                .max().orElse(0);
        return String.format("%s-%02d", dimension.code(), dernier + 1);
    }

    private AnalyseDto versDto(Analyse a) {
        List<Facteur> tous = facteurs.findAllByAnalyseIdOrderByCode(a.getId());
        Set<UUID> lies = tous.stream().map(Facteur::getEnjeuId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> references = lies.isEmpty() ? Map.of()
                : enjeux.findAllByDirectionIdAndIdIn(a.getDirectionId(), lies).stream()
                        .collect(Collectors.toMap(Enjeu::getId, Enjeu::getReference));
        List<CaseDto> cases = Arrays.stream(Dimension.values()).filter(d -> d.methode() == a.getMethode())
                .map(d -> new CaseDto(d, d.libelle(), d.type(), tous.stream().filter(f -> f.getDimension() == d)
                        .map(f -> new FacteurDto(f.getId(), f.getCode(), a.getReference() + "/" + f.getCode(), d, f.getLibelle(),
                                f.getDescription(), f.getSens(), f.getHorizon(), f.getNiveau(), f.getEnjeuId(),
                                f.getEnjeuId() == null ? null : references.get(f.getEnjeuId())))
                        .toList()))
                .toList();
        return new AnalyseDto(a.getId(), a.getReference(), a.getMethode(), a.getTitre(), a.getPerimetre(), a.getDateAnalyse(),
                a.getParticipants(), a.getStatut(), a.getCurrentUserfullName(), modifiable(a), cases);
    }

    private static Map<String, Object> releve(Analyse a) {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("titre", a.getTitre());
        releve.put("perimetre", a.getPerimetre());
        releve.put("dateAnalyse", a.getDateAnalyse());
        releve.put("participants", a.getParticipants());
        return releve;
    }

    private static Journal.Objet objet(Analyse a) {
        return new Journal.Objet("Analyse", a.getId(), a.getReference(), a.getDirectionId());
    }
}
