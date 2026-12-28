package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.CanalEchange;
import com.qualiapproche.contexte.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.enumeration.StatutReleveEcoute;
import com.qualiapproche.contexte.enumeration.TypeInteraction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Un échange avec une partie intéressée, et ce qui en ressort. */
@Entity
@Table(name = "pip_releve_ecoute",
        indexes = {
                @Index(name = "idx_releve_ecoute_pi", columnList = "direction_id,partie_interessee_id"),
                @Index(name = "idx_releve_ecoute_ref", columnList = "reference", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ReleveEcoute extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false, unique = true)
    private String reference;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200)
    private String partieInteresseeDenomination;

    @Column(name = "date_releve", nullable = false)
    private LocalDate dateReleve;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_interaction", length = 50, nullable = false)
    private TypeInteraction typeInteraction;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal", length = 50)
    private CanalEchange canal;

    @Column(name = "animateur_id", nullable = false)
    private UUID animateurId;

    @Column(name = "participants_ids", columnDefinition = "TEXT")
    private String participantsIds;

    @Column(name = "participants_noms", columnDefinition = "TEXT")
    private String participantsNoms;

    @Column(name = "synthese", length = 2000, nullable = false)
    private String synthese;

    @Enumerated(EnumType.STRING)
    @Column(name = "satisfaction_percue", length = 50)
    private NiveauSatisfaction satisfactionPercue;

    @Column(name = "signaux", columnDefinition = "TEXT")
    private String signaux;

    @Column(name = "suites", columnDefinition = "TEXT")
    private String suites;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 30, nullable = false)
    private StatutReleveEcoute statut;

    @Column(name = "archive_le")
    private LocalDateTime archiveLe;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public void valider() {
        this.statut = StatutReleveEcoute.VALIDE;
    }

    public void archiver() {
        this.archiveLe = LocalDateTime.now();
        this.statut = StatutReleveEcoute.ARCHIVE;
    }
}
