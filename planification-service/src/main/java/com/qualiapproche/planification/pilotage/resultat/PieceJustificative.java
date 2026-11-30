package com.qualiapproche.planification.pilotage.resultat;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.storage.FichierStocke;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/** Un fichier de preuve joint à un résultat : sur le serveur d'objets, la base n'en garde que la référence. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "piece_justificative")
public class PieceJustificative extends AuditEntity implements FichierStocke {

    @Column(name = "resultat_mesure_id", nullable = false)
    private UUID resultatMesureId;

    /** Nom d'origine du fichier. */
    @Column(name = "nom", nullable = false)
    private String nom;

    @Column(name = "ext", length = 20)
    private String ext;

    /** Type MIME. */
    @Column(name = "type", length = 150)
    private String type;

    /** Référence de l'objet sur le serveur de fichiers. */
    @Column(name = "url", nullable = false, length = 500)
    private String url;
}
