package com.qualiapproche.contexte;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Critere;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.MethodeEvaluation;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.MethodeIdentification;
import com.qualiapproche.contexte.enumeration.MethodeVerification;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import com.qualiapproche.contexte.enumeration.TypeActionEnjeu;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.enumeration.TypeMethode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Des fiches prêtes à l'emploi pour les tests. */
public final class Fiches {

    public static final UUID DIRECTION = UUID.randomUUID();

    private Fiches() {
    }

    /** Un enjeu dont la fiche peut être soumise. */
    public static Enjeu complete(StatutEnjeu statut) {
        Enjeu e = new Enjeu();
        e.setId(UUID.randomUUID());
        e.setDirectionId(DIRECTION);
        e.setReference("ENJ-2026-001");
        e.setIntitule("Obligation de facturation électronique");
        e.setDescription("La réglementation impose la facture électronique.");
        e.setType(TypeEnjeu.EXTERNE);
        e.setCategorieId(UUID.randomUUID());
        e.setSens(SensInfluence.MIXTE);
        e.setMethodeIdentification(MethodeIdentification.DIRECTE);
        e.setOrigine(OrigineEnjeu.VEILLE_REGLEMENTAIRE);
        e.setDateIdentification(LocalDate.now());
        e.setLieClimat(false);
        e.setResponsableId("responsable");
        e.setResponsableNom("Awa Traoré");
        e.setCreatedById("createur");
        e.getEntites().add(new StructureConcernee(DIRECTION, "DG", "Direction générale"));
        e.setStatut(statut);
        return e;
    }

    /** Le même, évalué pertinent et prêt à être proposé à la validation. */
    public static Enjeu evalue(Priorite priorite) {
        Enjeu e = complete(StatutEnjeu.A_VALIDER);
        e.setNiveauPertinence(NiveauPertinence.PERTINENT);
        e.setJustification("Le système de facturation doit être refondu avant l'échéance.");
        e.setPriorite(priorite);
        e.setInfluence("Impose de refondre la facturation.");
        e.getProcessus().add(new StructureConcernee(UUID.randomUUID(), "GFC", "Gestion financière"));
        e.getReperes().add(UUID.randomUUID());
        e.setSurveillantId("surveillant");
        e.setModalitesSurveillance("Veille mensuelle.");
        e.setFrequenceMois(12);
        return e;
    }

    public static PlanTraitement plan(Enjeu enjeu, StrategieReponse strategie) {
        PlanTraitement p = new PlanTraitement();
        p.setId(UUID.randomUUID());
        p.setEnjeuId(enjeu.getId());
        p.setDirectionId(DIRECTION);
        p.setStrategie(strategie);
        if (strategie == StrategieReponse.SURVEILLER) {
            p.setJustificationStrategie("Aucun levier interne : la réglementation s'impose à tous.");
        } else {
            p.setObjectif("Transmettre toutes les factures par voie électronique");
            p.setCritereEfficacite("100 % des factures transmises au 30/06/2027");
            p.setDateEvaluationPrevue(LocalDate.now().plusMonths(8));
        }
        return p;
    }

    /** Une action complète, au brouillon. */
    public static ActionEnjeu action(Enjeu enjeu) {
        ActionEnjeu a = new ActionEnjeu();
        a.setId(UUID.randomUUID());
        a.setEnjeuId(enjeu.getId());
        a.setDirectionId(DIRECTION);
        a.setStatut(StatutAction.BROUILLON);
        a.setIntitule("Raccorder la facturation");
        a.setDescription("Raccorder le logiciel à la plateforme.");
        a.setTypeAction(TypeActionEnjeu.ADAPTATION);
        a.setPriorite(Priorite.MOYENNE);
        a.setProcessusId(UUID.randomUUID());
        a.setProcessusLibelle("Gestion financière");
        a.setResponsableId(UUID.randomUUID());
        a.setResponsableNom("Issa Koné");
        a.setDateDebutPrevue(LocalDate.now());
        a.setDateEcheance(LocalDate.now().plusMonths(6));
        a.setDateVerificationPrevue(LocalDate.now().plusMonths(7));
        a.setBudgetEstime(new BigDecimal("1000000"));
        a.setCritereEfficacite("Toutes les factures passent par la plateforme");
        a.setMethodeVerification(MethodeVerification.INDICATEUR);
        a.setMoyensSurveillance("Réunion mensuelle");
        a.setFrequenceSuivi(FrequenceSuivi.MENSUELLE);
        return a;
    }

    public static ConfigurationEnjeux reglages() {
        ConfigurationEnjeux c = new ConfigurationEnjeux();
        c.setDirectionId(DIRECTION);
        c.setMethodeDefaut(TypeMethode.PONDEREE);
        c.setFrequenceHaute(6);
        c.setFrequenceMoyenne(12);
        c.setFrequenceBasse(12);
        c.setFrequenceNonPertinent(24);
        c.setArbitrageHaute(true);
        c.setArbitrageConfidentiel(true);
        c.setArbitrageClimat(true);
        c.setSeuilBudgetArbitrage(new BigDecimal("5000000"));
        return c;
    }

    /** La cotation livrée : 25/25/20/20/10, seuils 60 et 40, priorité haute à 75. */
    public static MethodeEvaluation cotation() {
        MethodeEvaluation m = new MethodeEvaluation();
        m.setNumero(1);
        m.setSeuilPertinent(new BigDecimal("60"));
        m.setSeuilAExaminer(new BigDecimal("40"));
        m.setSeuilPrioriteHaute(new BigDecimal("75"));
        int[] poids = {25, 25, 20, 20, 10};
        for (int i = 0; i < poids.length; i++) {
            m.getCriteres().add(new Critere("C" + (i + 1), "Critère " + (i + 1), poids[i], null));
        }
        return m;
    }

    public static Map<String, Integer> notes(int... notes) {
        Map<String, Integer> parCritere = new LinkedHashMap<>();
        for (int i = 0; i < notes.length; i++) {
            parCritere.put("C" + (i + 1), notes[i]);
        }
        return parCritere;
    }
}
