package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.RisqueLieModifie;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.dto.CotationOpportuniteDto;
import com.qualiapproche.planification.dto.CotationOpportuniteSaisie;
import com.qualiapproche.planification.dto.JournalDto;
import com.qualiapproche.planification.dto.MesureBeneficeDto;
import com.qualiapproche.planification.dto.MesureBeneficeSaisie;
import com.qualiapproche.planification.dto.OpportuniteDto;
import com.qualiapproche.planification.dto.OpportuniteResumeDto;
import com.qualiapproche.planification.dto.OpportuniteSaisie;
import com.qualiapproche.planification.dto.ValeurDto;
import com.qualiapproche.planification.entities.CotationOpportunite;
import com.qualiapproche.planification.entities.MesureBenefice;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.PrioriteOpportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.enumeration.StrategieOpportunite;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.numerotation.NumerotationDesOpportunites;
import com.qualiapproche.planification.repository.CotationOpportuniteRepository;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import com.qualiapproche.planification.repository.MesureBeneficeRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.OpportuniteSpecification;
import com.qualiapproche.planification.repository.RisqueRepository;
import com.qualiapproche.planification.utils.PermissionsRisques;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Le registre et le cycle de vie des opportunités, en relation avec le moteur de circuits. */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpportuniteService {

    static final String ENTITE = "Opportunite";
    static final String EN_COURS = "EN_COURS";
    static final String MOTIF_REEXAMEN = "Réexamen à échéance";
    static final int ECHELLE_COTATION = 5;

    private static final int INTITULE_MIN = 5;
    private static final int TEXTE_COURT_MAX = 255;
    private static final int UNITE_MAX = 50;

    private final OpportuniteRepository depot;
    private final CotationOpportuniteRepository cotations;
    private final MesureBeneficeRepository mesures;
    private final ProcessusService processus;
    private final NumerotationDesOpportunites numerotation;
    private final RisqueRepository risques;
    private final Journal journal;
    private final JournalPilotageRepository historique;
    private final PermissionChecker perm;
    private final CircuitDesOpportunites circuit;
    private final CategorieService categories;
    private final EngagementDesActions engagement;
    private final AnnonceAuxEnjeux annonces;

    /** Le registre paginé en base, filtré par processus et statut ; tri par référence descendante par défaut. */
    @Transactional(readOnly = true)
    public Page<OpportuniteResumeDto> registre(UUID processusId, StatutOpportunite statut, Pageable pageable) {
        UUID directionId = DirectionCourante.exiger();
        Page<Opportunite> page = depot.findAll(
                OpportuniteSpecification.de(directionId, processusId, statut),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "reference"), CHAMPS_TRIABLES));
        return page.map(OpportuniteService::resume);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la référence descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("reference", "intitule", "statut", "porteurNom",
            "score", "priorite", "dateReexamen", "processusLibelle");

    @Transactional(readOnly = true)
    public OpportuniteDto lire(UUID id) {
        return versDto(deLaDirection(id));
    }

    @Transactional
    public OpportuniteDto creer(OpportuniteSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        Opportunite opportunite = new Opportunite();
        opportunite.setDirectionId(directionId);
        opportunite.setStatut(StatutOpportunite.BROUILLON);
        recopier(saisie, opportunite);
        opportunite.setReference(numerotation.opportunite(directionId, LocalDate.now().getYear()));
        Opportunite cree = depot.save(opportunite);
        journal.creation(objet(cree));
        circuit.ouvrir(cree);
        declarerLesFaits(cree);
        return versDto(cree);
    }

    @Transactional
    public OpportuniteDto modifier(UUID id, OpportuniteSaisie saisie) {
        Opportunite opportunite = deLaDirection(id);
        exigerDePouvoirModifier(opportunite);
        if (saisie != null && saisie.processusId() != null && !saisie.processusId().equals(opportunite.getProcessusId())
                && opportunite.getStatut() != StatutOpportunite.BROUILLON) {
            throw refus("Le processus d'une opportunité ne change plus après le brouillon.");
        }
        Map<String, Object> avant = opportunite.releve();
        String porteurAvant = opportunite.getPorteurId();
        recopier(saisie, opportunite);
        Opportunite modifie = depot.save(opportunite);
        journal.modifications(objet(modifie), avant, modifie.releve());
        if (modifie.getPorteurId() != null && !modifie.getPorteurId().equals(porteurAvant)) {
            circuit.designerTitulaire(modifie.getId(), modifie.getPorteurId());
        }
        declarerLesFaits(modifie);
        return versDto(modifie);
    }

    @Transactional
    public OpportuniteDto coter(UUID id, CotationOpportuniteSaisie saisie) {
        Opportunite opportunite = deLaDirection(id);
        exigerDePouvoirModifier(opportunite);
        if (opportunite.getStatut() != StatutOpportunite.IDENTIFIEE) {
            throw conflit("Seule une opportunité identifiée, à l'étape Évaluation, peut être cotée.");
        }
        if (saisie == null) {
            throw refus("La cotation est obligatoire.");
        }
        int attractivite = surLEchelle(saisie.attractivite(), "attractivité");
        int faisabilite = surLEchelle(saisie.faisabilite(), "faisabilité");
        int score = attractivite * faisabilite;
        PrioriteOpportunite priorite = PrioriteOpportunite.de(score);

        CotationOpportunite cotation = CotationOpportunite.builder()
                .opportuniteId(opportunite.getId())
                .attractivite(attractivite)
                .faisabilite(faisabilite)
                .score(score)
                .priorite(priorite)
                .commentaire(texte(saisie.commentaire()))
                .build();
        cotation.setDirectionId(opportunite.getDirectionId());
        cotations.save(cotation);

        Map<String, Object> avant = opportunite.releve();
        opportunite.setScore(score);
        opportunite.setPriorite(priorite);
        Opportunite cote = depot.save(opportunite);
        journal.modifications(objet(cote), avant, cote.releve());
        declarerLesFaits(cote);
        return versDto(cote);
    }

    @Transactional(readOnly = true)
    public List<CotationOpportuniteDto> cotations(UUID id) {
        Opportunite opportunite = deLaDirection(id);
        return cotations.findAllByOpportuniteIdOrderByCreatedAtDesc(opportunite.getId()).stream()
                .map(CotationOpportuniteDto::de).toList();
    }

    @Transactional
    public OpportuniteDto mesurer(UUID id, MesureBeneficeSaisie saisie) {
        Opportunite opportunite = deLaDirection(id);
        exigerDePouvoirModifier(opportunite);
        if (opportunite.getStatut() != StatutOpportunite.EN_CONCRETISATION) {
            throw conflit("Les bénéfices se mesurent pendant la concrétisation de l'opportunité.");
        }
        if (saisie == null || saisie.mesureLe() == null || saisie.valeur() == null) {
            throw refus("La date et la valeur de la mesure sont obligatoires.");
        }
        BigDecimal base = opportunite.getValeurBase();
        BigDecimal cible = opportunite.getValeurCible();
        if (base == null || cible == null || base.compareTo(cible) == 0) {
            throw refus("Renseignez une base et une cible distinctes avant de mesurer le bénéfice.");
        }
        BigDecimal jauge = CalculBenefice.jauge(base, cible, saisie.valeur());
        MesureBenefice mesure = MesureBenefice.builder()
                .opportuniteId(opportunite.getId())
                .mesureLe(saisie.mesureLe())
                .valeur(saisie.valeur())
                .jauge(jauge)
                .commentaire(texte(saisie.commentaire()))
                .build();
        mesure.setDirectionId(opportunite.getDirectionId());
        mesures.save(mesure);

        Map<String, Object> avant = opportunite.releve();
        opportunite.setBeneficesMesures(true);
        if (opportunite.getDerniereMesureLe() == null || !saisie.mesureLe().isBefore(opportunite.getDerniereMesureLe())) {
            opportunite.setDerniereMesureLe(saisie.mesureLe());
            opportunite.setValeurActuelle(saisie.valeur());
        }
        Opportunite mesuree = depot.save(opportunite);
        journal.modifications(objet(mesuree), avant, mesuree.releve());
        declarerLesFaits(mesuree);
        return versDto(mesuree);
    }

    @Transactional(readOnly = true)
    public List<MesureBeneficeDto> mesures(UUID id) {
        Opportunite opportunite = deLaDirection(id);
        return mesures.findAllByOpportuniteIdOrderByMesureLeDescCreatedAtDesc(opportunite.getId()).stream()
                .map(MesureBeneficeDto::de).toList();
    }

    @Transactional(readOnly = true)
    public List<JournalDto> historique(UUID id) {
        Opportunite opportunite = deLaDirection(id);
        return historique.findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(opportunite.getDirectionId(), opportunite.getId())
                .stream().map(JournalDto::de).toList();
    }

    /**
     * Point d'entrée du consommateur des rappels OPPORTUNITE.
     *
     * @param champs valeurs saisies sur la transition, indexées par nom : strategie, dateReexamen, motifAbandon
     */
    @Transactional
    public void surDecisionDuCircuit(UUID id, String statutCircuit, String etat, String decision,
                                     String commentaire, Map<String, Object> champs) {
        Opportunite opportunite = depot.findById(id).orElse(null);
        if (opportunite == null) {
            log.warn("Rappel du circuit pour une opportunité inconnue : {}.", id);
            return;
        }
        String action = code(decision);
        StatutOpportunite apres = statutApres(statutCircuit, etat, action);
        if (apres == null) {
            log.warn("Opportunité {} : état « {} » ({}) sans statut correspondant, fiche inchangée.",
                    opportunite.getReference(), etat, statutCircuit);
            return;
        }
        verifierDecision(action, opportunite);
        Map<String, Object> valeurs = champs == null ? Map.of() : champs;
        appliquerLesChamps(action, valeurs, opportunite);

        StatutOpportunite avant = opportunite.getStatut();
        opportunite.setStatut(apres);
        if (apres != StatutOpportunite.EN_ATTENTE) {
            opportunite.setDateReexamen(null);
        }
        if (apres != StatutOpportunite.ABANDONNEE) {
            opportunite.setMotifAbandon(null);
        }
        Opportunite enregistre = depot.save(opportunite);
        if (avant != apres) {
            journal.action(objet(enregistre), actionDuJournal(apres), "statut", avant,
                    commentaire == null || commentaire.isBlank() ? apres : apres + " — " + commentaire.strip());
        }
        if (avant != apres && (apres == StatutOpportunite.IDENTIFIEE || apres == StatutOpportunite.EN_CONCRETISATION)) {
            circuit.designerTitulaire(enregistre.getId(), enregistre.getPorteurId());
        }
        if ("RETENIR".equals(action) && avant != StatutOpportunite.EN_CONCRETISATION) {
            engagement.deLOpportunite(enregistre);
        }
        if (apres.termine() && avant != apres) {
            annonces.opportunite(enregistre, RisqueLieModifie.Evenement.CLOS);
        }
    }

    /** Le compte des actions de l'opportunité a changé : les faits de son circuit s'en déduisent. */
    @Transactional
    public void surAvancementDesPlans(UUID id, int total, int soldes) {
        Opportunite opportunite = depot.findById(id).orElse(null);
        if (opportunite == null) {
            log.warn("Avancement des actions d'une opportunité inconnue : {}.", id);
            return;
        }
        opportunite.setPlansTotal(total);
        opportunite.setPlansSoldes(soldes);
        declarerLesFaits(depot.save(opportunite));
    }

    @Transactional(readOnly = true)
    public List<UUID> reexamensEchus(LocalDate jour) {
        return depot.findAllByStatutAndDateReexamenLessThanEqual(StatutOpportunite.EN_ATTENTE, jour).stream()
                .map(Opportunite::getId).toList();
    }

    /** Ouvre le nouveau circuit de décision d'une opportunité reportée parvenue à échéance. */
    @Transactional
    public boolean rouvrirSiReexamenEchu(UUID id, LocalDate jour) {
        Opportunite opportunite = depot.findById(id).orElse(null);
        if (opportunite == null || opportunite.getStatut() != StatutOpportunite.EN_ATTENTE
                || opportunite.getDateReexamen() == null || opportunite.getDateReexamen().isAfter(jour)) {
            return false;
        }
        circuit.ouvrirALaDecision(opportunite);
        // La nouvelle instance ne porte aucun fait : ceux de la précédente sont tous redéclarés.
        opportunite.setFaits(null);
        LocalDate echeance = opportunite.getDateReexamen();
        opportunite.setStatut(StatutOpportunite.EVALUEE);
        opportunite.setDateReexamen(null);
        Opportunite rouvert = depot.save(opportunite);
        journal.action(objet(rouvert), ActionJournal.REOUVERTURE, "statut", StatutOpportunite.EN_ATTENTE,
                StatutOpportunite.EVALUEE + " — " + MOTIF_REEXAMEN + " (" + echeance + ")");
        declarerLesFaits(rouvert);
        circuit.annoncerLeReexamen(rouvert.getId(), MOTIF_REEXAMEN);
        annonces.opportunite(rouvert, RisqueLieModifie.Evenement.ROUVERT);
        return true;
    }

    Opportunite deLaDirection(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id)
                .filter(o -> directionId.equals(o.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucune opportunité ne porte cet identifiant : " + id,
                        HttpStatus.NOT_FOUND));
    }

    static List<String> manquants(Opportunite opportunite) {
        List<String> manquants = new ArrayList<>();
        if (opportunite.getDescription() == null) {
            manquants.add("Description");
        }
        if (opportunite.getPorteurId() == null) {
            manquants.add("Porteur");
        }
        return manquants;
    }

    static StatutOpportunite statutDeLEtape(String etat) {
        if (etat == null) {
            return null;
        }
        try {
            return StatutOpportunite.valueOf(etat.strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static StatutOpportunite statutApres(String statutCircuit, String etat, String decision) {
        return switch (decision) {
            case "REPORTER" -> StatutOpportunite.EN_ATTENTE;
            case "ABANDONNER" -> StatutOpportunite.ABANDONNEE;
            case "DECLARER_REALISEE" -> StatutOpportunite.REALISEE;
            default -> EN_COURS.equalsIgnoreCase(statutCircuit) ? statutDeLEtape(etat) : null;
        };
    }

    private void verifierDecision(String decision, Opportunite opportunite) {
        if ("CONCRETISATION_TERMINEE".equals(decision) && !opportunite.plansSoldes()) {
            throw conflit("La concrétisation ne peut être présentée au bilan que lorsque toutes ses actions sont soldées.");
        }
        if ("DECLARER_REALISEE".equals(decision)) {
            if (!opportunite.plansSoldes()) {
                throw conflit("Une opportunité ne peut être déclarée réalisée avec une action non soldée.");
            }
            if (!opportunite.isBeneficesMesures() && !mesures.existsByOpportuniteId(opportunite.getId())) {
                throw conflit("Une mesure de bénéfice est obligatoire avant de déclarer l'opportunité réalisée.");
            }
        }
    }

    private static void appliquerLesChamps(String decision, Map<String, Object> champs, Opportunite opportunite) {
        if ("RETENIR".equals(decision)) {
            String strategie = texte(champ(champs, "strategie"));
            if (strategie == null) {
                throw refus("La stratégie EXPLOITER, PARTAGER ou AMELIORER est obligatoire pour retenir l'opportunité.");
            }
            try {
                opportunite.setStrategie(StrategieOpportunite.valueOf(strategie.toUpperCase()));
            } catch (IllegalArgumentException e) {
                throw refus("La stratégie doit valoir EXPLOITER, PARTAGER ou AMELIORER.");
            }
        }
        if ("REPORTER".equals(decision)) {
            String date = texte(champ(champs, "dateReexamen"));
            if (date == null) {
                throw refus("La date de réexamen est obligatoire pour reporter une opportunité.");
            }
            try {
                opportunite.setDateReexamen(LocalDate.parse(date));
            } catch (DateTimeParseException e) {
                throw refus("La date de réexamen doit respecter le format AAAA-MM-JJ.");
            }
        }
        if ("ABANDONNER".equals(decision)) {
            String motif = texte(champ(champs, "motifAbandon"));
            if (motif == null) {
                throw refus("Le motif d'abandon est obligatoire.");
            }
            opportunite.setMotifAbandon(motif);
        }
    }

    private void recopier(OpportuniteSaisie saisie, Opportunite cible) {
        if (saisie == null) {
            throw refus("La fiche opportunité est obligatoire.");
        }
        String intitule = texte(saisie.intitule());
        if (intitule == null || intitule.length() < INTITULE_MIN) {
            throw refus("L'intitulé est obligatoire (5 caractères minimum).");
        }
        if (saisie.processusId() == null) {
            throw refus("Le processus de l'opportunité est obligatoire.");
        }
        if (!saisie.processusId().equals(cible.getProcessusId())) {
            StructureDto structure = processusDeLaDirection(saisie.processusId());
            cible.setProcessusId(structure.getId());
            cible.setProcessusLibelle(structure.getLibelleLong() != null
                    ? structure.getLibelleLong() : structure.getLibelleCourt());
        }
        cible.setIntitule(borne(intitule, TEXTE_COURT_MAX, "L'intitulé"));
        cible.setDescription(texte(saisie.description()));
        cible.setCategorie(categories.exigerPour(saisie.categorieId(), TypeElementRO.OPPORTUNITE, cible.getCategorieId()));
        cible.setCategorieId(saisie.categorieId());
        cible.setPorteurId(texte(saisie.porteurId()));
        cible.setPorteurNom(cible.getPorteurId() == null ? null : texte(saisie.porteurNom()));
        cible.setResponsableId(texte(saisie.responsableId()));
        cible.setResponsableNom(cible.getResponsableId() == null ? null : texte(saisie.responsableNom()));
        cible.setBeneficeAttendu(texte(saisie.beneficeAttendu()));
        cible.setIndicateur(borne(texte(saisie.indicateur()), TEXTE_COURT_MAX, "L'indicateur"));
        cible.setUnite(borne(texte(saisie.unite()), UNITE_MAX, "L'unité"));
        if (saisie.valeurBase() != null && saisie.valeurCible() != null
                && saisie.valeurBase().compareTo(saisie.valeurCible()) == 0) {
            throw refus("La base et la cible de l'indicateur doivent être distinctes.");
        }
        cible.setValeurBase(saisie.valeurBase());
        cible.setValeurCible(saisie.valeurCible());
        cible.setRisquesIds(risquesDeLaDirection(saisie.risquesIds(), cible.getDirectionId()));
    }

    private StructureDto processusDeLaDirection(UUID processusId) {
        StructureDto structure = processus.processusANommer(processusId);
        if (!Objects.equals(processus.directionDe(structure), processus.maDirection())) {
            throw refus("Ce processus n'appartient pas à votre direction.");
        }
        return structure;
    }

    private Set<UUID> risquesDeLaDirection(List<UUID> identifiants, UUID directionId) {
        Set<UUID> ids = identifiants == null ? new LinkedHashSet<>() : new LinkedHashSet<>(identifiants);
        ids.remove(null);
        if (ids.isEmpty()) {
            return ids;
        }
        List<Risque> lies = risques.findAllById(ids);
        if (lies.size() != ids.size() || lies.stream().anyMatch(r -> !directionId.equals(r.getDirectionId()))) {
            throw refus("Les risques liés doivent exister et appartenir à votre direction.");
        }
        return ids;
    }

    private void exigerDePouvoirModifier(Opportunite opportunite) {
        if (opportunite.getStatut().termine() || opportunite.getStatut() == StatutOpportunite.EN_ATTENTE) {
            throw conflit("L'opportunité " + opportunite.getReference() + " est " + opportunite.getStatut().libelle()
                    + " : sa fiche ne se modifie pas dans cet état.");
        }
        String moi = SecurityUtils.getCurrentUserId();
        boolean porteur = moi != null && moi.equals(opportunite.getPorteurId());
        boolean responsable = moi != null && moi.equals(opportunite.getResponsableId());
        boolean declarant = moi != null && moi.equals(opportunite.getCreatedById())
                && opportunite.getStatut() == StatutOpportunite.BROUILLON;
        if (!porteur && !responsable && !declarant && !perm.detient(PermissionsRisques.GESTION)) {
            throw new BusinessException("Seuls le porteur, le responsable, le déclarant au brouillon et le gestionnaire "
                    + "des risques modifient cette opportunité.", HttpStatus.FORBIDDEN);
        }
    }

    private void declarerLesFaits(Opportunite opportunite) {
        circuit.decrire(opportunite.getId(), DescriptionDeLOpportunite.de(opportunite));
        Map<FaitsDeLOpportunite, Boolean> faits = FaitsDeLOpportunite.etablir(opportunite);
        Set<String> dejaEtablis = FaitsDeLOpportunite.lire(opportunite.getFaits());
        faits.forEach((fait, etabli) -> {
            if (etabli != dejaEtablis.contains(fait.name())) {
                circuit.declarer(opportunite.getId(), fait.name(), etabli);
            }
        });
        String ecrits = FaitsDeLOpportunite.ecrire(faits);
        if (!ecrits.equals(opportunite.getFaits() == null ? "" : opportunite.getFaits())) {
            opportunite.setFaits(ecrits);
            depot.save(opportunite);
        }
    }

    static Journal.Objet objet(Opportunite opportunite) {
        return new Journal.Objet(ENTITE, opportunite.getId(), opportunite.getReference(), opportunite.getProcessusId(),
                opportunite.getDirectionId());
    }

    static OpportuniteResumeDto resume(Opportunite opportunite) {
        return new OpportuniteResumeDto(opportunite.getId(), opportunite.getReference(), opportunite.getIntitule(),
                opportunite.getProcessusId(), opportunite.getProcessusLibelle(), ValeurDto.de(opportunite.getStatut()),
                opportunite.getPorteurNom(), opportunite.getScore(), ValeurDto.de(opportunite.getPriorite()),
                CalculBenefice.jauge(opportunite.getValeurBase(), opportunite.getValeurCible(),
                        opportunite.getValeurActuelle()), opportunite.getDateReexamen());
    }

    private static OpportuniteDto versDto(Opportunite opportunite) {
        return new OpportuniteDto(opportunite.getId(), opportunite.getReference(), opportunite.getIntitule(),
                opportunite.getDescription(), opportunite.getProcessusId(), opportunite.getProcessusLibelle(),
                opportunite.getPorteurId(), opportunite.getPorteurNom(), opportunite.getResponsableId(),
                opportunite.getResponsableNom(), opportunite.getBeneficeAttendu(), opportunite.getIndicateur(),
                opportunite.getUnite(), opportunite.getValeurBase(), opportunite.getValeurCible(),
                opportunite.getValeurActuelle(), CalculBenefice.jauge(opportunite.getValeurBase(),
                        opportunite.getValeurCible(), opportunite.getValeurActuelle()),
                ValeurDto.de(opportunite.getStatut()), opportunite.getScore(), ValeurDto.de(opportunite.getPriorite()),
                ValeurDto.de(opportunite.getStrategie()), opportunite.getDateReexamen(), opportunite.getMotifAbandon(),
                List.copyOf(opportunite.getRisquesIds()), opportunite.getPlansTotal(), opportunite.getPlansSoldes(),
                manquants(opportunite), opportunite.getCategorieId(), opportunite.getCategorie(),
                opportunite.getCurrentUserfullName(), opportunite.getCreatedAt(),
                opportunite.getVersion());
    }

    private static ActionJournal actionDuJournal(StatutOpportunite statut) {
        return switch (statut) {
            case IDENTIFIEE -> ActionJournal.SOUMISSION;
            case ABANDONNEE -> ActionJournal.REJET;
            case EN_ATTENTE -> ActionJournal.RENVOI;
            case EVALUEE, EN_CONCRETISATION, REALISEE -> ActionJournal.VALIDATION;
            default -> ActionJournal.MODIFICATION;
        };
    }

    private static int surLEchelle(Integer valeur, String axe) {
        if (valeur == null || valeur < 1 || valeur > ECHELLE_COTATION) {
            throw refus("L'" + axe + " va de 1 à " + ECHELLE_COTATION + ".");
        }
        return valeur;
    }

    private static String champ(Map<String, Object> champs, String nom) {
        Object valeur = champs.get(nom);
        return valeur == null ? null : valeur.toString();
    }

    private static String code(String valeur) {
        return valeur == null ? "" : valeur.strip().toUpperCase();
    }

    private static String borne(String valeur, int max, String champ) {
        if (valeur != null && valeur.length() > max) {
            throw refus(champ + " tient en " + max + " caractères.");
        }
        return valeur;
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }

    private static BusinessException conflit(String message) {
        return new BusinessException(message, HttpStatus.CONFLICT);
    }
}
