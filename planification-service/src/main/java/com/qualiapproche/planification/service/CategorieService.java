package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.CategorieDto;
import com.qualiapproche.planification.dto.CategorieSaisie;
import com.qualiapproche.planification.dto.ValeurDto;
import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.enumeration.TypeCategorie;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.CategorieRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les catégories de risques et d'opportunités de la direction (UC-05).
 *
 * <p>Une liste est livrée à la première lecture ; l'administrateur ({@code RSK_CONFIG}) l'adapte
 * ensuite. Garde-fous : deux niveaux au plus, pas deux libellés identiques au même niveau, une
 * sous-catégorie du même type que sa catégorie (ou d'une catégorie commune aux deux), et une
 * catégorie utilisée ne se supprime pas — elle se retire. Renommer une catégorie renomme son
 * libellé sur les fiches qui la portent ; chaque changement passe au journal.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategorieService {

    static final String ENTITE = "CategorieRO";
    static final String SEPARATEUR = " › ";
    private static final int LIBELLE_MAX = 100;
    private static final int DESCRIPTION_MAX = 500;

    /** La liste livrée : libellé et type, dans l'ordre d'affichage. */
    static final List<Map.Entry<String, TypeCategorie>> LIVREES = List.of(
            Map.entry("Stratégique", TypeCategorie.LES_DEUX),
            Map.entry("Opérationnel", TypeCategorie.LES_DEUX),
            Map.entry("Financier", TypeCategorie.LES_DEUX),
            Map.entry("Conformité réglementaire", TypeCategorie.RISQUE),
            Map.entry("Santé et sécurité au travail", TypeCategorie.RISQUE),
            Map.entry("Environnement", TypeCategorie.LES_DEUX),
            Map.entry("Image et réputation", TypeCategorie.LES_DEUX),
            Map.entry("Systèmes d'information", TypeCategorie.LES_DEUX),
            Map.entry("Fournisseurs et sous-traitance", TypeCategorie.LES_DEUX),
            Map.entry("Ressources humaines", TypeCategorie.LES_DEUX),
            Map.entry("Partenariats et marchés", TypeCategorie.OPPORTUNITE),
            Map.entry("Innovation et amélioration", TypeCategorie.OPPORTUNITE));

    private final CategorieRepository depot;
    private final List<CategoriesUtilisees> utilisateurs;
    private final PlatformTransactionManager transactions;
    private final Journal journal;

    /** Les catégories de la direction, livrées si elles n'existent pas encore ; d'un type et actives sur demande. */
    @Transactional(readOnly = true)
    public List<CategorieDto> lister(TypeElementRO pour, boolean activesSeulement) {
        List<Categorie> toutes = deLaDirection(DirectionCourante.exiger());
        Map<UUID, Categorie> parId = toutes.stream().collect(Collectors.toMap(Categorie::getId, Function.identity()));
        List<CategorieDto> liste = new ArrayList<>();
        for (Categorie racine : enfants(toutes, null)) {
            ajouter(liste, racine, parId, pour, activesSeulement);
            for (Categorie enfant : enfants(toutes, racine.getId())) {
                ajouter(liste, enfant, parId, pour, activesSeulement);
            }
        }
        return liste;
    }

    @Transactional
    public CategorieDto creer(CategorieSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        List<Categorie> toutes = deLaDirection(directionId);
        Categorie categorie = new Categorie();
        categorie.setDirectionId(directionId);
        categorie.setActive(true);
        recopier(saisie, categorie, toutes);
        if (saisie.ordre() == null) {
            categorie.setOrdre(enfants(toutes, categorie.getParentId()).stream().mapToInt(Categorie::getOrdre).max().orElse(0) + 1);
        }
        Categorie creee = depot.save(categorie);
        journal.creation(objet(creee));
        return versDto(creee, toutes);
    }

    @Transactional
    public CategorieDto modifier(UUID id, CategorieSaisie saisie) {
        Categorie categorie = deLaDirection(id, DirectionCourante.exiger());
        List<Categorie> toutes = depot.findAllByDirectionIdOrderByOrdreAscLibelleAsc(categorie.getDirectionId());
        Map<String, Object> avant = releve(categorie);
        String ancienLibelle = categorie.getLibelle();
        UUID ancienParent = categorie.getParentId();
        recopier(saisie, categorie, toutes);
        if (saisie.active() != null && saisie.active() != categorie.isActive()) {
            changerLEtat(categorie, saisie.active(), toutes);
        }
        Categorie modifiee = depot.save(categorie);
        if (!ancienLibelle.equals(modifiee.getLibelle()) || !Objects.equals(ancienParent, modifiee.getParentId())) {
            // Les fiches gardent le chemin complet : le sien change, et celui de ses sous-catégories.
            Map<UUID, Categorie> parId = new LinkedHashMap<>();
            toutes.forEach(t -> parId.put(t.getId(), t));
            parId.put(modifiee.getId(), modifiee);
            List<Categorie> concernees = new ArrayList<>();
            concernees.add(modifiee);
            toutes.stream().filter(c -> modifiee.getId().equals(c.getParentId())).forEach(concernees::add);
            for (Categorie c : concernees) {
                String chemin = chemin(c, parId);
                utilisateurs.forEach(u -> u.renommer(c.getId(), chemin));
            }
        }
        journal.modifications(objet(modifiee), avant, releve(modifiee));
        return versDto(modifiee, toutes);
    }

    /** Supprime une catégorie que rien ne porte ; une catégorie utilisée, ou qui a des sous-catégories, se retire. */
    @Transactional
    public void supprimer(UUID id) {
        Categorie categorie = deLaDirection(id, DirectionCourante.exiger());
        if (!depot.findAllByParentId(categorie.getId()).isEmpty()) {
            throw new BusinessException("« " + categorie.getLibelle() + " » a des sous-catégories : supprimez-les "
                    + "d'abord, ou retirez la catégorie.", HttpStatus.CONFLICT);
        }
        long utilisations = utilisations(categorie.getId());
        if (utilisations > 0) {
            throw new BusinessException("« " + categorie.getLibelle() + " » classe " + utilisations
                    + " fiche(s) : elle ne se supprime pas, retirez-la.", HttpStatus.CONFLICT);
        }
        depot.delete(categorie);
        journal.action(objet(categorie), com.qualiapproche.planification.enumeration.ActionJournal.ARCHIVAGE,
                "categorie", categorie.getLibelle(), "supprimée");
    }

    /**
     * La catégorie choisie pour une fiche : de la direction, du bon type, et active — sauf si la
     * fiche la porte déjà, car une catégorie retirée reste sur les fiches qui l'avaient.
     *
     * @return son chemin complet, recopié sur la fiche ; nul si aucune catégorie n'est choisie
     */
    @Transactional(readOnly = true)
    public String exigerPour(UUID categorieId, TypeElementRO element, UUID dejaPortee) {
        if (categorieId == null) {
            return null;
        }
        UUID directionId = DirectionCourante.exiger();
        Categorie categorie = depot.findById(categorieId).filter(c -> directionId.equals(c.getDirectionId()))
                .orElseThrow(() -> refus("Cette catégorie n'existe pas dans votre organisation."));
        if (!categorie.getType().pour(element)) {
            throw refus("La catégorie « " + categorie.getLibelle() + " » ne classe pas les "
                    + (element == TypeElementRO.RISQUE ? "risques." : "opportunités."));
        }
        if (!categorie.isActive() && !categorieId.equals(dejaPortee)) {
            throw refus("La catégorie « " + categorie.getLibelle() + " » est retirée : choisissez-en une autre.");
        }
        return chemin(categorie, depot.findAllByDirectionIdOrderByOrdreAscLibelleAsc(directionId));
    }

    /**
     * La sous-catégorie de risques choisie comme niveau d'un périmètre d'analyse : de la
     * direction, du bon type, active, et de second niveau.
     */
    @Transactional(readOnly = true)
    public Categorie exigerSousCategoriePourPerimetre(UUID categorieId) {
        exigerPour(categorieId, TypeElementRO.RISQUE, null);
        Categorie categorie = depot.findById(categorieId).orElseThrow();
        if (categorie.getParentId() == null) {
            throw refus("Choisissez une sous-catégorie de risques : « " + categorie.getLibelle()
                    + " » est une catégorie.");
        }
        return categorie;
    }

    /** La catégorie et ses sous-catégories : choisir une catégorie dans un filtre retient aussi ses sous-catégories. */
    @Transactional(readOnly = true)
    public Set<UUID> etSesSousCategories(UUID categorieId) {
        if (categorieId == null) {
            return null;
        }
        Set<UUID> ids = new HashSet<>();
        ids.add(categorieId);
        depot.findAllByParentId(categorieId).forEach(c -> ids.add(c.getId()));
        return ids;
    }

    /** Le chemin d'une catégorie, pour l'en-tête d'un rapport ; nul si elle n'existe pas. */
    @Transactional(readOnly = true)
    public String chemin(UUID categorieId) {
        if (categorieId == null) {
            return null;
        }
        return depot.findById(categorieId)
                .map(c -> chemin(c, depot.findAllByDirectionIdOrderByOrdreAscLibelleAsc(c.getDirectionId())))
                .orElse(null);
    }

    /** La catégorie de premier niveau d'une catégorie : une sous-catégorie se compte avec sa catégorie. */
    @Transactional(readOnly = true)
    public Map<UUID, String> racines(UUID directionId) {
        List<Categorie> toutes = depot.findAllByDirectionIdOrderByOrdreAscLibelleAsc(directionId);
        Map<UUID, Categorie> parId = toutes.stream().collect(Collectors.toMap(Categorie::getId, Function.identity()));
        Map<UUID, String> racines = new LinkedHashMap<>();
        for (Categorie c : toutes) {
            Categorie racine = c.getParentId() == null ? c : parId.getOrDefault(c.getParentId(), c);
            racines.put(c.getId(), racine.getLibelle());
        }
        return racines;
    }

    /** Les catégories de la direction, livrées si elle n'en a encore aucune. */
    List<Categorie> deLaDirection(UUID directionId) {
        if (!depot.existsByDirectionId(directionId)) {
            livrer(directionId);
        }
        return depot.findAllByDirectionIdOrderByOrdreAscLibelleAsc(directionId);
    }

    /** Dans sa propre transaction : la lecture appelante peut être en lecture seule. */
    private void livrer(UUID directionId) {
        TransactionTemplate aPart = new TransactionTemplate(transactions);
        aPart.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            aPart.executeWithoutResult(etat -> {
                if (depot.existsByDirectionId(directionId)) {
                    return;
                }
                int ordre = 1;
                for (Map.Entry<String, TypeCategorie> livree : LIVREES) {
                    Categorie c = Categorie.builder().libelle(livree.getKey()).type(livree.getValue()).ordre(ordre++).build();
                    c.setDirectionId(directionId);
                    depot.save(c);
                }
            });
            log.info("Catégories de risques livrées à la direction {}.", directionId);
        } catch (DataIntegrityViolationException concurrence) {
            log.debug("Catégories de risques livrées en parallèle à la direction {}.", directionId);
        }
    }

    private void recopier(CategorieSaisie saisie, Categorie cible, List<Categorie> toutes) {
        if (saisie == null || saisie.libelle() == null || saisie.libelle().isBlank()) {
            throw refus("Le libellé de la catégorie est obligatoire.");
        }
        String libelle = saisie.libelle().strip();
        if (libelle.length() > LIBELLE_MAX) {
            throw refus("Le libellé tient en " + LIBELLE_MAX + " caractères.");
        }
        String description = saisie.description() == null || saisie.description().isBlank() ? null : saisie.description().strip();
        if (description != null && description.length() > DESCRIPTION_MAX) {
            throw refus("La description tient en " + DESCRIPTION_MAX + " caractères.");
        }
        if (saisie.type() == null) {
            throw refus("Précisez si la catégorie classe les risques, les opportunités ou les deux.");
        }
        UUID parentId = saisie.parentId();
        if (parentId != null) {
            if (parentId.equals(cible.getId())) {
                throw refus("Une catégorie ne peut pas être sa propre sous-catégorie.");
            }
            Categorie parent = toutes.stream().filter(c -> c.getId().equals(parentId)).findFirst()
                    .orElseThrow(() -> refus("La catégorie parente n'existe pas dans votre organisation."));
            if (parent.getParentId() != null) {
                throw refus("Deux niveaux au plus : « " + parent.getLibelle() + " » est déjà une sous-catégorie.");
            }
            if (cible.getId() != null && toutes.stream().anyMatch(c -> cible.getId().equals(c.getParentId()))) {
                throw refus("« " + cible.getLibelle() + " » a des sous-catégories : elle reste au premier niveau.");
            }
            if (!parent.getType().accueille(saisie.type())) {
                throw refus("« " + parent.getLibelle() + " » classe les " + parent.getType().libelle().toLowerCase()
                        + " : une sous-catégorie ne peut pas classer autre chose.");
            }
            if (!parent.isActive() && (saisie.active() == null || saisie.active())) {
                throw refus("« " + parent.getLibelle() + " » est retirée : elle n'accueille pas de sous-catégorie active.");
            }
        }
        if (cible.getId() != null && saisie.type() != cible.getType()) {
            toutes.stream().filter(c -> cible.getId().equals(c.getParentId()) && !saisie.type().accueille(c.getType()))
                    .findFirst().ifPresent(c -> {
                        throw refus("La sous-catégorie « " + c.getLibelle() + " » ne serait plus du même type.");
                    });
        }
        boolean doublon = toutes.stream().anyMatch(c -> !Objects.equals(c.getId(), cible.getId())
                && Objects.equals(c.getParentId(), parentId) && c.getLibelle().equalsIgnoreCase(libelle));
        if (doublon) {
            throw refus("La catégorie « " + libelle + " » existe déjà à ce niveau.");
        }
        cible.setLibelle(libelle);
        cible.setDescription(description);
        cible.setType(saisie.type());
        cible.setParentId(parentId);
        if (saisie.ordre() != null) {
            cible.setOrdre(Math.max(0, saisie.ordre()));
        }
    }

    /** Retirer une catégorie retire ses sous-catégories ; la remettre exige que sa catégorie soit active. */
    private void changerLEtat(Categorie categorie, boolean active, List<Categorie> toutes) {
        if (active && categorie.getParentId() != null) {
            toutes.stream().filter(c -> c.getId().equals(categorie.getParentId()) && !c.isActive()).findFirst()
                    .ifPresent(p -> {
                        throw refus("Remettez d'abord la catégorie « " + p.getLibelle() + " ».");
                    });
        }
        categorie.setActive(active);
        if (!active) {
            toutes.stream().filter(c -> categorie.getId().equals(c.getParentId()) && c.isActive()).forEach(c -> {
                c.setActive(false);
                depot.save(c);
            });
        }
    }

    private Categorie deLaDirection(UUID id, UUID directionId) {
        return depot.findById(id).filter(c -> directionId.equals(c.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucune catégorie ne porte cet identifiant : " + id,
                        HttpStatus.NOT_FOUND));
    }

    private long utilisations(UUID categorieId) {
        return utilisateurs.stream().mapToLong(u -> u.utilisations(categorieId)).sum();
    }

    private void ajouter(List<CategorieDto> liste, Categorie c, Map<UUID, Categorie> parId, TypeElementRO pour,
                         boolean activesSeulement) {
        if (pour != null && !c.getType().pour(pour) || activesSeulement && !c.isActive()) {
            return;
        }
        liste.add(versDto(c, parId));
    }

    private CategorieDto versDto(Categorie c, List<Categorie> toutes) {
        Map<UUID, Categorie> parId = new LinkedHashMap<>();
        toutes.forEach(t -> parId.put(t.getId(), t));
        parId.put(c.getId(), c);
        return versDto(c, parId);
    }

    private CategorieDto versDto(Categorie c, Map<UUID, Categorie> parId) {
        return new CategorieDto(c.getId(), c.getLibelle(), chemin(c, parId), c.getDescription(), ValeurDto.de(c.getType()),
                c.getParentId(), c.getParentId() == null ? 1 : 2, c.getOrdre(), c.isActive(), utilisations(c.getId()),
                c.getVersion());
    }

    private static String chemin(Categorie c, List<Categorie> toutes) {
        Map<UUID, Categorie> parId = toutes.stream().collect(Collectors.toMap(Categorie::getId, Function.identity()));
        return chemin(c, parId);
    }

    static String chemin(Categorie c, Map<UUID, Categorie> parId) {
        Categorie parent = c.getParentId() == null ? null : parId.get(c.getParentId());
        return parent == null ? c.getLibelle() : parent.getLibelle() + SEPARATEUR + c.getLibelle();
    }

    private static List<Categorie> enfants(List<Categorie> toutes, UUID parentId) {
        return toutes.stream().filter(c -> Objects.equals(c.getParentId(), parentId))
                .sorted(Comparator.comparingInt(Categorie::getOrdre).thenComparing(Categorie::getLibelle))
                .toList();
    }

    private static Journal.Objet objet(Categorie c) {
        return new Journal.Objet(ENTITE, c.getId(), c.getLibelle(), c.getDirectionId(), c.getDirectionId());
    }

    private static Map<String, Object> releve(Categorie c) {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("libelle", c.getLibelle());
        releve.put("description", c.getDescription());
        releve.put("type", c.getType());
        releve.put("parentId", c.getParentId());
        releve.put("ordre", c.getOrdre());
        releve.put("active", c.isActive());
        return releve;
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
