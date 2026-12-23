package com.qualiapproche.workflow.service;

import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.workflow.model.DescriptionDeDossier;
import com.qualiapproche.workflow.model.WorkflowFieldValue;
import com.qualiapproche.workflow.repository.DescriptionDeDossierRepository;
import com.qualiapproche.workflow.repository.WorkflowFieldValueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ce que l'on sait d'un dossier au-delà de son circuit : sa description, et les saisies des décisions. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DescriptionsDesDossiers {

    /** Dans combien de mois le module réexaminera le dossier si la décision du jour le maintient. */
    static final String MOIS_AVANT_REVUE = "moisAvantRevue";
    static final String DATE_PROCHAINE_REVUE = "dateProchaineRevue";
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final DescriptionDeDossierRepository depot;
    private final WorkflowFieldValueRepository saisies;

    /** Remplace la description du dossier, sauf si une plus récente est déjà enregistrée. */
    @Transactional
    public void enregistrer(DescriptionDuDossier description) {
        String id = description.getRessourceId().toString();
        DescriptionDeDossier enPlace = depot.findById(id).orElse(null);
        if (enPlace != null && enPlace.getDecriteLe() != null && description.getDecriteLe() != null
                && enPlace.getDecriteLe().isAfter(description.getDecriteLe())) {
            log.info("Dossier {} : description ignorée, une plus récente est déjà enregistrée.", id);
            return;
        }
        Map<String, String> valeurs = new HashMap<>(description.getValeurs() == null ? Map.of() : description.getValeurs());
        depot.save(new DescriptionDeDossier(id, valeurs, description.getDecriteLe()));
    }

    @Transactional
    public void oublier(UUID ressourceId) {
        depot.deleteById(ressourceId.toString());
    }

    /**
     * Les valeurs du dossier : sa description, puis ce qui a été saisi au fil des décisions de
     * l'instance (la dernière saisie d'un champ l'emporte). Jamais {@code null}.
     */
    public Map<String, String> valeurs(String ressourceId, String instanceId) {
        Map<String, String> valeurs = new HashMap<>();
        saisiesDe(instanceId).forEach(s -> {
            if (s.getFieldName() != null && s.getValue() != null) {
                valeurs.put(s.getFieldName(), lisible(s.getValue()));
            }
        });
        if (ressourceId != null) {
            depot.findById(ressourceId).ifPresent(d -> valeurs.putAll(d.getValeurs()));
        }
        String mois = valeurs.get(MOIS_AVANT_REVUE);
        if (mois != null && mois.matches("\\d{1,3}")) {
            // Le module ne fixe la date qu'après la décision, qui est justement ce qu'on annonce.
            valeurs.putIfAbsent(DATE_PROCHAINE_REVUE, LocalDate.now().plusMonths(Long.parseLong(mois)).format(JOUR));
        }
        return valeurs;
    }

    private List<WorkflowFieldValue> saisiesDe(String instanceId) {
        try {
            return instanceId == null || instanceId.isBlank() ? List.of()
                    : saisies.saisiesDesInstances(List.of(UUID.fromString(instanceId)));
        } catch (IllegalArgumentException e) {
            return List.of();
        }
    }

    /** Une date saisie se lit au format français ; le reste est rendu tel quel. */
    private static String lisible(String valeur) {
        if (!valeur.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return valeur;
        }
        try {
            return LocalDate.parse(valeur).format(JOUR);
        } catch (DateTimeParseException e) {
            return valeur;
        }
    }
}
