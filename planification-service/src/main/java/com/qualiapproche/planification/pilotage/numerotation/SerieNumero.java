package com.qualiapproche.planification.pilotage.numerotation;

import com.qualiapproche.common.serie.AbstractSerieEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Les séries de numérotation du service (objectifs, indicateurs). Voir {@link AbstractSerieEntity}. */
@Entity
@Table(name = "serie_numero")
public class SerieNumero extends AbstractSerieEntity {
}
