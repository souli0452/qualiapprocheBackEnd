package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.storage.FichierStocke;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Un fichier joint à une action du registre ; la base n'en garde que la référence. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "piece_action_ro")
public class PieceDAction extends AuditEntity implements FichierStocke {

    @Column(name = "action_id", nullable = false)
    private UUID actionId;

    @Column(name = "nom", nullable = false)
    private String nom;

    @Column(name = "ext", length = 20)
    private String ext;

    @Column(name = "type", length = 150)
    private String type;

    @Column(name = "url", nullable = false, length = 500)
    private String url;
}
