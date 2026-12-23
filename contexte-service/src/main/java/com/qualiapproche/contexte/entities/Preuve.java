package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.storage.FichierStocke;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Un fichier de preuve joint à une action ou à une évaluation : la base n'en garde que la référence. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_piece_jointe")
public class Preuve extends AuditEntity implements FichierStocke {

    /** L'action ou l'évaluation qu'elle appuie. */
    @Column(name = "ressource_id", nullable = false)
    private UUID ressourceId;

    @Column(name = "nom", nullable = false)
    private String nom;

    @Column(name = "ext", length = 20)
    private String ext;

    @Column(name = "type", length = 150)
    private String type;

    @Column(name = "url", nullable = false, length = 500)
    private String url;
}
