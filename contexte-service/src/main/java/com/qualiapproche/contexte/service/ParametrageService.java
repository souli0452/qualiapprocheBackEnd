package com.qualiapproche.contexte.service;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.dto.CategorieDto;
import com.qualiapproche.contexte.dto.CategorieSaisie;
import com.qualiapproche.contexte.dto.MethodeDto;
import com.qualiapproche.contexte.dto.MethodeSaisie;
import com.qualiapproche.contexte.dto.ParametrageDto;
import com.qualiapproche.contexte.dto.ReglagesSaisie;
import com.qualiapproche.contexte.dto.RepereDto;
import com.qualiapproche.contexte.dto.RepereSaisie;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Critere;
import com.qualiapproche.contexte.entities.MethodeEvaluation;
import com.qualiapproche.contexte.entities.Repere;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NatureRepere;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.ConfigurationRepository;
import com.qualiapproche.contexte.repository.MethodeEvaluationRepository;
import com.qualiapproche.contexte.repository.RepereRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Le paramétrage du module, tenu par chaque direction (RG-ENJ-121). */
@Service
@RequiredArgsConstructor
public class ParametrageService {

    /** Les fréquences de revue admises, en mois. */
    public static final Set<Integer> FREQUENCES = Set.of(1, 3, 6, 12, 24);

    private static final int POIDS_TOTAL = 100;

    private final SemisDuParametrage semis;
    private final ConfigurationRepository configurations;
    private final MethodeEvaluationRepository methodes;
    private final CategorieRepository categories;
    private final RepereRepository reperes;
    private final Journal journal;

    @Transactional
    public ParametrageDto lire() {
        UUID directionId = DirectionCourante.exiger();
        return versDto(semis.garantir(directionId));
    }

    /** Les réglages d'une direction, y compris hors de toute requête (rappel du circuit). */
    @Transactional
    public ConfigurationEnjeux reglages(UUID directionId) {
        return semis.garantir(directionId);
    }

    @Transactional
    public MethodeEvaluation methodeActive(UUID directionId) {
        semis.garantir(directionId);
        return methodes.findByDirectionIdAndActiveTrue(directionId)
                .orElseThrow(() -> Saisie.conflit("Aucune cotation pondérée n'est publiée : voyez le paramétrage des enjeux."));
    }

    @Transactional
    public ParametrageDto regler(ReglagesSaisie saisie) {
        ConfigurationEnjeux c = semis.garantir(DirectionCourante.exiger());
        Map<String, Object> avant = releve(c);
        if (saisie.methodeDefaut() != null) {
            c.setMethodeDefaut(saisie.methodeDefaut());
        }
        c.setFrequenceHaute(frequence(saisie.frequenceHaute(), c.getFrequenceHaute()));
        c.setFrequenceMoyenne(frequence(saisie.frequenceMoyenne(), c.getFrequenceMoyenne()));
        c.setFrequenceBasse(frequence(saisie.frequenceBasse(), c.getFrequenceBasse()));
        c.setFrequenceNonPertinent(frequence(saisie.frequenceNonPertinent(), c.getFrequenceNonPertinent()));
        c.setArbitrageHaute(ou(saisie.arbitrageHaute(), c.isArbitrageHaute()));
        c.setArbitrageConfidentiel(ou(saisie.arbitrageConfidentiel(), c.isArbitrageConfidentiel()));
        c.setArbitrageClimat(ou(saisie.arbitrageClimat(), c.isArbitrageClimat()));
        if (saisie.seuilBudgetArbitrage() != null) {
            if (saisie.seuilBudgetArbitrage().signum() < 0) {
                throw Saisie.refus("Le seuil budgétaire ne peut pas être négatif.");
            }
            c.setSeuilBudgetArbitrage(saisie.seuilBudgetArbitrage());
        }
        c.setRecapitulatifQuotidien(ou(saisie.recapitulatifQuotidien(), c.isRecapitulatifQuotidien()));
        ConfigurationEnjeux reglee = configurations.save(c);
        journal.modifications(objet("ConfigurationEnjeux", reglee.getId(), null, reglee.getDirectionId()), avant, releve(reglee));
        return versDto(reglee);
    }

    /** Les versions successives de la cotation, la plus récente d'abord. */
    @Transactional(readOnly = true)
    public List<MethodeDto> versions() {
        return methodes.findAllByDirectionIdOrderByNumeroDesc(DirectionCourante.exiger()).stream().map(MethodeDto::de).toList();
    }

    /** Publie une nouvelle version de la cotation ; la précédente reste, inactive, avec ses évaluations. */
    @Transactional
    public MethodeDto publier(MethodeSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        MethodeEvaluation precedente = methodeActive(directionId);
        MethodeEvaluation nouvelle = new MethodeEvaluation();
        nouvelle.setDirectionId(directionId);
        nouvelle.setSeuilPertinent(seuil(saisie.seuilPertinent(), "Le seuil « pertinent »"));
        nouvelle.setSeuilAExaminer(seuil(saisie.seuilAExaminer(), "Le seuil « à examiner »"));
        nouvelle.setSeuilPrioriteHaute(seuil(saisie.seuilPrioriteHaute(), "Le seuil de priorité haute"));
        if (nouvelle.getSeuilAExaminer().compareTo(nouvelle.getSeuilPertinent()) >= 0
                || nouvelle.getSeuilPertinent().compareTo(nouvelle.getSeuilPrioriteHaute()) > 0) {
            throw Saisie.refus("Les seuils doivent se suivre : à examiner, puis pertinent, puis priorité haute.");
        }
        nouvelle.setCriteres(criteres(saisie.criteres()));
        // L'index n'admet qu'une version active : l'ancienne s'efface en base avant que la nouvelle n'entre.
        precedente.setActive(false);
        methodes.saveAndFlush(precedente);
        nouvelle.setNumero(precedente.getNumero() + 1);
        nouvelle.setActive(true);
        MethodeEvaluation publiee = methodes.save(nouvelle);
        journal.action(objet("MethodeEvaluation", publiee.getId(), "v" + publiee.getNumero(), directionId),
                ActionJournal.CREATION, "version", precedente.getNumero(), publiee.getNumero());
        return MethodeDto.de(publiee);
    }

    @Transactional
    public CategorieDto enregistrerCategorie(UUID id, CategorieSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        semis.garantir(directionId);
        Categorie c = id == null ? new Categorie() : categories.findByIdAndDirectionId(id, directionId)
                .orElseThrow(() -> Saisie.introuvable("Catégorie introuvable."));
        List<Categorie> toutes = categories.findAllByDirectionIdOrderByOrdreAscLibelleAsc(directionId);
        String code = Saisie.obligatoire(saisie.code(), 20, "Le code").toUpperCase(Locale.ROOT);
        if (toutes.stream().anyMatch(a -> !a.getId().equals(id) && a.getCode().equalsIgnoreCase(code))) {
            throw Saisie.conflit("Une catégorie porte déjà le code « " + code + " ».");
        }
        if (saisie.typeApplicable() == null) {
            throw Saisie.refus("Précisez si la catégorie classe les enjeux internes, externes ou les deux.");
        }
        List<Categorie> enfants = toutes.stream().filter(a -> id != null && id.equals(a.getParentId())).toList();
        if (saisie.parentId() != null) {
            Categorie parent = toutes.stream().filter(a -> a.getId().equals(saisie.parentId())).findFirst()
                    .orElseThrow(() -> Saisie.refus("La catégorie parente n'existe pas dans votre organisation."));
            if (parent.getParentId() != null || parent.getId().equals(id) || !enfants.isEmpty()) {
                throw Saisie.refus("Deux niveaux au plus : une catégorie et ses sous-catégories.");
            }
            if (!parent.getTypeApplicable().accueille(saisie.typeApplicable())) {
                throw Saisie.refus("La sous-catégorie ne peut classer que ce que classe « " + parent.getLibelle() + " ».");
            }
        }
        if (enfants.stream().anyMatch(e -> !saisie.typeApplicable().accueille(e.getTypeApplicable()))) {
            throw Saisie.refus("Une sous-catégorie ne serait plus du même type que sa catégorie.");
        }
        c.setDirectionId(directionId);
        c.setCode(code);
        c.setLibelle(Saisie.obligatoire(saisie.libelle(), 100, "Le libellé"));
        c.setTypeApplicable(saisie.typeApplicable());
        c.setParentId(saisie.parentId());
        c.setActif(ou(saisie.actif(), c.isActif()));
        c.setOrdre(saisie.ordre() != null ? saisie.ordre() : id == null ? toutes.size() + 1 : c.getOrdre());
        Categorie enregistree = categories.save(c);
        journal.action(objet("Categorie", enregistree.getId(), code, directionId),
                id == null ? ActionJournal.CREATION : ActionJournal.MODIFICATION, "categorie", null, enregistree.getLibelle());
        return CategorieDto.de(enregistree);
    }

    @Transactional
    public RepereDto enregistrerRepere(UUID id, RepereSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        semis.garantir(directionId);
        Repere r = id == null ? new Repere() : reperes.findByIdAndDirectionId(id, directionId)
                .orElseThrow(() -> Saisie.introuvable("Orientation ou résultat attendu introuvable."));
        NatureRepere nature = id == null ? saisie.nature() : r.getNature();
        if (nature == null) {
            throw Saisie.refus("Précisez s'il s'agit d'une orientation ou d'un résultat attendu.");
        }
        String code = Saisie.obligatoire(saisie.code(), 20, "Le code").toUpperCase(Locale.ROOT);
        List<Repere> tous = reperes.findAllByDirectionIdOrderByNatureAscOrdreAscCodeAsc(directionId);
        if (tous.stream().anyMatch(a -> !a.getId().equals(id) && a.getNature() == nature && a.getCode().equalsIgnoreCase(code))) {
            throw Saisie.conflit("Le code « " + code + " » est déjà pris.");
        }
        r.setDirectionId(directionId);
        r.setNature(nature);
        r.setCode(code);
        r.setLibelle(Saisie.obligatoire(saisie.libelle(), 255, "Le libellé"));
        r.setHorizon(Saisie.borne(saisie.horizon(), 50, "L'horizon"));
        r.setActif(ou(saisie.actif(), r.isActif()));
        r.setOrdre(saisie.ordre() != null ? saisie.ordre() : id == null ? tous.size() + 1 : r.getOrdre());
        Repere enregistre = reperes.save(r);
        journal.action(objet("Repere", enregistre.getId(), code, directionId),
                id == null ? ActionJournal.CREATION : ActionJournal.MODIFICATION, "repere", null, enregistre.getLibelle());
        return RepereDto.de(enregistre);
    }

    /**
     * Vérifie la catégorie et la sous-catégorie d'une fiche (RG-ENJ-012) : de la direction, du type de
     * l'enjeu, et active — sauf si la fiche la portait déjà.
     */
    @Transactional
    public void verifierCategories(UUID categorieId, UUID sousCategorieId, TypeEnjeu type, Set<UUID> dejaPortees) {
        UUID directionId = DirectionCourante.exiger();
        semis.garantir(directionId);
        if (categorieId != null) {
            Categorie categorie = choisie(categorieId, directionId, type, dejaPortees);
            if (categorie.getParentId() != null) {
                throw Saisie.refus("« " + categorie.getLibelle() + " » est une sous-catégorie : choisissez d'abord sa catégorie.");
            }
        }
        if (sousCategorieId != null
                && !Objects.equals(choisie(sousCategorieId, directionId, type, dejaPortees).getParentId(), categorieId)) {
            throw Saisie.refus("La sous-catégorie n'appartient pas à la catégorie choisie.");
        }
    }

    /** Refuse un repère inconnu de la direction, ou retiré sans que la fiche ne le porte déjà. */
    @Transactional(readOnly = true)
    public void verifierReperes(Set<UUID> ids, Set<UUID> dejaPortes) {
        if (ids.isEmpty()) {
            return;
        }
        List<Repere> trouves = reperes.findAllByDirectionIdAndIdIn(DirectionCourante.exiger(), ids);
        if (trouves.size() != ids.size()) {
            throw Saisie.refus("Une orientation ou un résultat attendu n'existe pas dans votre organisation.");
        }
        trouves.stream().filter(r -> !r.isActif() && !dejaPortes.contains(r.getId())).findFirst().ifPresent(r -> {
            throw Saisie.refus("« " + r.getLibelle() + " » est retiré : choisissez-en un autre.");
        });
    }

    private Categorie choisie(UUID id, UUID directionId, TypeEnjeu type, Set<UUID> dejaPortees) {
        Categorie categorie = categories.findByIdAndDirectionId(id, directionId)
                .orElseThrow(() -> Saisie.refus("Cette catégorie n'existe pas dans votre organisation."));
        if (!categorie.getTypeApplicable().classe(type)) {
            throw Saisie.refus("La catégorie « " + categorie.getLibelle() + " » ne classe pas les enjeux de type "
                    + type.libelle().toLowerCase(Locale.ROOT) + ".");
        }
        if (!categorie.isActif() && !dejaPortees.contains(id)) {
            throw Saisie.refus("La catégorie « " + categorie.getLibelle() + " » est retirée : choisissez-en une autre.");
        }
        return categorie;
    }

    private static List<Critere> criteres(List<Critere> saisis) {
        if (saisis == null || saisis.isEmpty()) {
            throw Saisie.refus("La cotation demande au moins un critère.");
        }
        Set<String> codes = new HashSet<>();
        List<Critere> criteres = new ArrayList<>();
        int total = 0;
        for (Critere c : saisis) {
            String code = Saisie.obligatoire(c.code(), 20, "Le code du critère").toUpperCase(Locale.ROOT);
            if (!codes.add(code)) {
                throw Saisie.refus("Le critère « " + code + " » figure deux fois.");
            }
            if (c.poids() < 0) {
                throw Saisie.refus("Le poids d'un critère ne peut pas être négatif.");
            }
            total += c.poids();
            criteres.add(new Critere(code, Saisie.obligatoire(c.libelle(), 150, "Le libellé du critère"), c.poids(),
                    Saisie.texte(c.aide())));
        }
        if (total != POIDS_TOTAL) {
            throw Saisie.refus("La somme des pondérations doit valoir 100 : elle vaut " + total + ".");
        }
        return criteres;
    }

    private static BigDecimal seuil(BigDecimal valeur, String champ) {
        if (valeur == null || valeur.signum() < 0 || valeur.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw Saisie.refus(champ + " doit être compris entre 0 et 100.");
        }
        return valeur;
    }

    private static int frequence(Integer saisie, int actuelle) {
        if (saisie == null) {
            return actuelle;
        }
        if (!FREQUENCES.contains(saisie)) {
            throw Saisie.refus("La fréquence de revue doit être de 1, 3, 6, 12 ou 24 mois.");
        }
        return saisie;
    }

    private static boolean ou(Boolean saisie, boolean actuel) {
        return saisie == null ? actuel : saisie;
    }

    private ParametrageDto versDto(ConfigurationEnjeux c) {
        UUID directionId = c.getDirectionId();
        List<RepereDto> tous = reperes.findAllByDirectionIdOrderByNatureAscOrdreAscCodeAsc(directionId).stream()
                .map(RepereDto::de).toList();
        return new ParametrageDto(c.getMethodeDefaut(), c.getFrequenceHaute(), c.getFrequenceMoyenne(), c.getFrequenceBasse(),
                c.getFrequenceNonPertinent(), c.isArbitrageHaute(), c.isArbitrageConfidentiel(), c.isArbitrageClimat(),
                c.getSeuilBudgetArbitrage(), c.isRecapitulatifQuotidien(), MethodeDto.de(methodeActive(directionId)),
                categories.findAllByDirectionIdOrderByOrdreAscLibelleAsc(directionId).stream().map(CategorieDto::de).toList(),
                tous.stream().filter(r -> r.nature() == NatureRepere.ORIENTATION).toList(),
                tous.stream().filter(r -> r.nature() == NatureRepere.RESULTAT_ATTENDU).toList());
    }

    private static Map<String, Object> releve(ConfigurationEnjeux c) {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("methodeDefaut", c.getMethodeDefaut());
        releve.put("frequenceHaute", c.getFrequenceHaute());
        releve.put("frequenceMoyenne", c.getFrequenceMoyenne());
        releve.put("frequenceBasse", c.getFrequenceBasse());
        releve.put("frequenceNonPertinent", c.getFrequenceNonPertinent());
        releve.put("arbitrageHaute", c.isArbitrageHaute());
        releve.put("arbitrageConfidentiel", c.isArbitrageConfidentiel());
        releve.put("arbitrageClimat", c.isArbitrageClimat());
        releve.put("recapitulatifQuotidien", c.isRecapitulatifQuotidien());
        releve.put("seuilBudgetArbitrage", c.getSeuilBudgetArbitrage().stripTrailingZeros().toPlainString());
        return releve;
    }

    private static Journal.Objet objet(String type, UUID id, String code, UUID directionId) {
        return new Journal.Objet(type, id, code, directionId);
    }
}
