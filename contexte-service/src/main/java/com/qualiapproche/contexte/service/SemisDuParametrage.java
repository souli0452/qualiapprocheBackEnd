package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Critere;
import com.qualiapproche.contexte.entities.MethodeEvaluation;
import com.qualiapproche.contexte.entities.Repere;
import com.qualiapproche.contexte.enumeration.NatureRepere;
import com.qualiapproche.contexte.enumeration.TypeApplicable;
import com.qualiapproche.contexte.enumeration.TypeMethode;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.ConfigurationRepository;
import com.qualiapproche.contexte.repository.MethodeEvaluationRepository;
import com.qualiapproche.contexte.repository.RepereRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Le paramétrage livré à une direction, posé à sa première utilisation puis laissé à elle.
 *
 * <p>Catégories inspirées des notes 2 et 3 du §4.1, critères et seuils du dossier de conception,
 * quatre résultats attendus. Les orientations stratégiques restent vides : elles n'appartiennent
 * qu'à la direction.</p>
 */
@Slf4j
@Component
public class SemisDuParametrage {

    private static final String[][] CATEGORIES = {
            {"POL", "Politique", "EXTERNE"}, {"ECO", "Économique", "EXTERNE"}, {"SOC", "Socioculturel", "EXTERNE"},
            {"TEC", "Technologique", "EXTERNE"}, {"ENV", "Environnemental et climatique", "EXTERNE"},
            {"LEG", "Légal et réglementaire", "EXTERNE"}, {"CON", "Concurrentiel et marché", "EXTERNE"},
            {"STR", "Stratégie et gouvernance", "INTERNE"}, {"RES", "Ressources humaines et compétences", "INTERNE"},
            {"INF", "Infrastructures et équipements", "INTERNE"}, {"CUL", "Valeurs et culture", "INTERNE"},
            {"PER", "Performance et processus", "INTERNE"}, {"CNA", "Connaissances organisationnelles", "INTERNE"},
            {"FIN", "Ressources financières", "INTERNE"}};

    private static final List<String> RESULTATS_ATTENDUS = List.of(
            "Fournir en permanence des produits et services conformes",
            "Accroître la satisfaction des clients",
            "Traiter les risques et opportunités liés au contexte",
            "Démontrer la conformité aux exigences applicables");

    static final List<Critere> CRITERES = List.of(
            new Critere("C1", "Influence sur l'orientation stratégique", 25, null),
            new Critere("C2", "Influence sur les résultats attendus du SMQ", 25, null),
            new Critere("C3", "Influence sur la satisfaction des clients", 20, null),
            new Critere("C4", "Influence sur la conformité des produits et services", 20, null),
            new Critere("C5", "Influence sur la performance des processus", 10, null));

    private final ConfigurationRepository configurations;
    private final MethodeEvaluationRepository methodes;
    private final CategorieRepository categories;
    private final RepereRepository reperes;
    private final TransactionTemplate aPart;

    public SemisDuParametrage(ConfigurationRepository configurations, MethodeEvaluationRepository methodes,
                              CategorieRepository categories, RepereRepository reperes,
                              PlatformTransactionManager transactions) {
        this.configurations = configurations;
        this.methodes = methodes;
        this.categories = categories;
        this.reperes = reperes;
        this.aPart = new TransactionTemplate(transactions);
        this.aPart.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Les réglages de la direction, semés s'ils n'existent pas encore. Dans une transaction à part :
     * deux premières lectures simultanées se heurtent à l'unicité, et la perdante relit simplement.
     */
    public ConfigurationEnjeux garantir(UUID directionId) {
        Optional<ConfigurationEnjeux> posee = configurations.findByDirectionId(directionId);
        if (posee.isPresent()) {
            return posee.get();
        }
        try {
            aPart.executeWithoutResult(t -> semer(directionId));
            log.info("Paramétrage des enjeux livré à la direction {}.", directionId);
        } catch (DataIntegrityViolationException concurrence) {
            log.debug("Paramétrage des enjeux livré en parallèle à la direction {}.", directionId);
        }
        return configurations.findByDirectionId(directionId).orElseThrow();
    }

    private void semer(UUID directionId) {
        ConfigurationEnjeux c = new ConfigurationEnjeux();
        c.setDirectionId(directionId);
        c.setMethodeDefaut(TypeMethode.PONDEREE);
        c.setFrequenceHaute(6);
        c.setFrequenceMoyenne(12);
        c.setFrequenceBasse(12);
        c.setFrequenceNonPertinent(24);
        c.setArbitrageHaute(true);
        c.setArbitrageConfidentiel(true);
        c.setArbitrageClimat(true);
        c.setSeuilBudgetArbitrage(new BigDecimal("5000000"));
        configurations.saveAndFlush(c);

        MethodeEvaluation m = new MethodeEvaluation();
        m.setDirectionId(directionId);
        m.setNumero(1);
        m.setSeuilPertinent(new BigDecimal("60"));
        m.setSeuilAExaminer(new BigDecimal("40"));
        m.setSeuilPrioriteHaute(new BigDecimal("75"));
        m.setActive(true);
        m.setCriteres(new ArrayList<>(CRITERES));
        methodes.save(m);

        int ordre = 1;
        for (String[] livree : CATEGORIES) {
            Categorie categorie = new Categorie();
            categorie.setDirectionId(directionId);
            categorie.setCode(livree[0]);
            categorie.setLibelle(livree[1]);
            categorie.setTypeApplicable(TypeApplicable.valueOf(livree[2]));
            categorie.setOrdre(ordre++);
            categories.save(categorie);
        }
        ordre = 1;
        for (String libelle : RESULTATS_ATTENDUS) {
            Repere repere = new Repere();
            repere.setDirectionId(directionId);
            repere.setNature(NatureRepere.RESULTAT_ATTENDU);
            repere.setCode("RA" + ordre);
            repere.setLibelle(libelle);
            repere.setOrdre(ordre++);
            reperes.save(repere);
        }
    }
}
