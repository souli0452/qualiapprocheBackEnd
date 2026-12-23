package com.qualiapproche.common.plan;

import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Une action qui traite un enjeu, un risque ou une opportunité : ce qui sera fait, dans quel
 * processus, et où elle en est de son circuit.
 *
 * <p>Les trois familles suivent des circuits de même forme ({@code circuitActionParDefaut} du
 * moteur) : la lecture de ses décisions est donc écrite ici une seule fois.</p>
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@MappedSuperclass
public abstract class AbstractActionDeTraitement extends AbstractPlanAction {

    /** Les codes de décision et de champ du circuit des actions, que les modules lisent. */
    public static final String SOLDER = "SOLDER_L_ACTION";
    public static final String DECLINER = "DECLINER_L_ACTION";
    public static final String REAFFECTER = "REAFFECTER_L_ACTION";
    public static final String CHAMP_CONSTAT = "constatEfficacite";
    public static final String CHAMP_RESPONSABLE = "responsableId";

    @Column(name = "intitule", nullable = false, length = 200)
    private String intitule;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "processus_id")
    private UUID processusId;

    @Column(name = "processus_libelle")
    private String processusLibelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 25)
    private StatutAction statut;

    /**
     * Applique une décision déjà prise au moteur.
     *
     * @return faux si l'action n'est pas en cours ou si l'état ne dit rien : elle reste inchangée
     */
    public boolean suivre(String decision, String etat, String constat, LocalDate jour) {
        StatutAction apres = SOLDER.equals(decision) ? StatutAction.SOLDEE : StatutAction.lire(etat);
        if (apres == null || statut == null || !statut.enCours()) {
            return false;
        }
        if (apres == StatutAction.REALISATION_A_VERIFIER) {
            setDateRealisation(jour);
        } else if (apres == StatutAction.A_REALISER) {
            setDateRealisation(null);
        }
        if (constat != null && !constat.isBlank()) {
            setConstatEfficacite(constat.strip());
        }
        statut = apres;
        return true;
    }

    @Override
    public boolean enRetard(LocalDate jour) {
        return statut != null && statut.enCours() && super.enRetard(jour);
    }
}
