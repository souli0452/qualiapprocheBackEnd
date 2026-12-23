package com.qualiapproche.planification.entities;

import com.qualiapproche.common.plan.AbstractActionDeTraitement;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Une action du registre des risques et des opportunités : ce que les deux familles gardent de plus que le tronc commun. */
@Getter
@Setter
@NoArgsConstructor
@MappedSuperclass
public abstract class ActionDuRegistre extends AbstractActionDeTraitement {

    @Column(name = "motif_annulation", columnDefinition = "text")
    private String motifAnnulation;

    @Column(name = "engagee_le")
    private LocalDate engageeLe;

    @Column(name = "dernier_rappel")
    private LocalDate dernierRappel;

    @Column(name = "derniere_relance")
    private LocalDate derniereRelance;

    /** Le risque ou l'opportunité qui la motive. */
    public abstract UUID getDossierId();

    public abstract TypeElementRO getTypeDossier();
}
