package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.plan.AbstractActionDeTraitement;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.MethodeVerification;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeActionEnjeu;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Une action du plan de traitement d'un enjeu (ISO 9001 §6.2.2) : quoi, avec quoi, par qui, pour quand, et comment on l'évalue. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_action")
public class ActionEnjeu extends AbstractActionDeTraitement {

    @Column(name = "enjeu_id", nullable = false)
    private UUID enjeuId;

    /** La boucle de traitement qui l'a demandée : seules celles de la boucle en cours comptent pour en sortir. */
    @Column(name = "boucle", nullable = false)
    private int boucle;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_action", length = 25)
    private TypeActionEnjeu typeAction;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", length = 10)
    private Priorite priorite;

    /** Informés, sans rôle dans le circuit. */
    @Column(name = "contributeurs", length = 500)
    private String contributeurs;

    @Column(name = "designe_par_nom")
    private String designeParNom;

    @Column(name = "date_debut_prevue")
    private LocalDate dateDebutPrevue;

    @Column(name = "nb_reports", nullable = false)
    private int nbReports;

    @Column(name = "avancement", nullable = false)
    private int avancement;

    @Column(name = "ressources_humaines", columnDefinition = "text")
    private String ressourcesHumaines;

    @Column(name = "ressources_materielles", columnDefinition = "text")
    private String ressourcesMaterielles;

    @Column(name = "ressources_externes", columnDefinition = "text")
    private String ressourcesExternes;

    @Column(name = "budget_estime", precision = 15, scale = 2)
    private BigDecimal budgetEstime;

    @Column(name = "budget_consomme", precision = 15, scale = 2)
    private BigDecimal budgetConsomme;

    @Column(name = "valeur_cible", length = 100)
    private String valeurCible;

    @Enumerated(EnumType.STRING)
    @Column(name = "methode_verification", length = 20)
    private MethodeVerification methodeVerification;

    @Column(name = "date_verification_prevue")
    private LocalDate dateVerificationPrevue;

    @Column(name = "moyens_surveillance", columnDefinition = "text")
    private String moyensSurveillance;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequence_suivi", length = 15)
    private FrequenceSuivi frequenceSuivi;

    /** Le motif de l'annulation, ou de la demande d'annulation tant que l'action est en cours. */
    @Column(name = "motif_annulation", columnDefinition = "text")
    private String motifAnnulation;

    @Column(name = "engagee_le")
    private LocalDate engageeLe;

    @Column(name = "dernier_rappel")
    private LocalDate dernierRappel;

    @Column(name = "derniere_relance")
    private LocalDate derniereRelance;

    /** La même action, à engager pour un autre enjeu : son circuit, son numéro et ses rappels, eux, recommencent. */
    public ActionEnjeu reprisePour(UUID autreEnjeuId, int boucleDuPlan) {
        ActionEnjeu a = new ActionEnjeu();
        a.setEnjeuId(autreEnjeuId);
        a.setBoucle(boucleDuPlan);
        a.setDirectionId(getDirectionId());
        a.setStatut(StatutAction.BROUILLON);
        a.setIntitule(getIntitule());
        a.setDescription(getDescription());
        a.setTypeAction(typeAction);
        a.setPriorite(priorite);
        a.setProcessusId(getProcessusId());
        a.setProcessusLibelle(getProcessusLibelle());
        a.setResponsableId(getResponsableId());
        a.setResponsableNom(getResponsableNom());
        a.setDesigneParNom(designeParNom);
        a.setContributeurs(contributeurs);
        a.setDateDebutPrevue(dateDebutPrevue);
        a.setDateEcheance(getDateEcheance());
        a.setNbReports(nbReports);
        a.setAvancement(getAvancement());
        a.setRessourcesHumaines(ressourcesHumaines);
        a.setRessourcesMaterielles(ressourcesMaterielles);
        a.setRessourcesExternes(ressourcesExternes);
        a.setBudgetEstime(budgetEstime);
        a.setBudgetConsomme(budgetConsomme);
        a.setCritereEfficacite(getCritereEfficacite());
        a.setValeurCible(valeurCible);
        a.setMethodeVerification(methodeVerification);
        a.setDateVerificationPrevue(dateVerificationPrevue);
        a.setMoyensSurveillance(moyensSurveillance);
        a.setFrequenceSuivi(frequenceSuivi);
        return a;
    }
}
