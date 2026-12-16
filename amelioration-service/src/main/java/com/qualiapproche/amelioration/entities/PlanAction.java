/*
package com.qualiapproche.amelioration.entities;
import com.qualiapproche.common.base.AuditEntity;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

import jakarta.persistence.Entity;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

@Getter
@Setter
@Entity
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(NON_NULL)
@SuperBuilder
@JsonIdentityInfo(generator = ObjectIdGenerators.PropertyGenerator.class, property = "id")
public class PlanAction extends AuditEntity{

    @lombok.Getter @lombok.Setter private String numeroOdre;
    @lombok.Getter @lombok.Setter private String causeIdentifiees;
    @lombok.Getter @lombok.Setter private String solutionRetenues;
    @lombok.Getter @lombok.Setter private String responsable;
    @lombok.Getter @lombok.Setter private String mail;
    @lombok.Getter @lombok.Setter private String numeroTelephone;
    @lombok.Getter @lombok.Setter private String dateEcheance;
    @ManyToOne
    @JoinColumn(name = "non_conformite_id", nullable = false)
    @lombok.Getter @lombok.Setter private NonConformite nonConformite;
}
*/

package com.qualiapproche.amelioration.entities;

import com.qualiapproche.common.base.AuditEntity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;
import com.qualiapproche.common.utils.StatutEnum;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Lob;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

@Getter
@Setter
@Entity
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@JsonInclude(NON_NULL)
@JsonIdentityInfo(generator = ObjectIdGenerators.PropertyGenerator.class, property = "id")
public class PlanAction extends AuditEntity {
  /**
   * Verrou optimiste : deux écritures concurrentes sur le même dossier — un webhook du circuit et la
   * saisie d'un utilisateur, deux décideurs — ne s'écrasent plus en silence ; la seconde reçoit un
   * conflit (409) et relit le dossier.
   */
  @jakarta.persistence.Version
  @jakarta.persistence.Column(name = "verrou_version", nullable = false)
  private long verrouVersion;


  private String numeroOdre;
  @Lob
  @Column(columnDefinition = "TEXT")
  private String observation;
  @Lob
  @Column(columnDefinition = "TEXT")
  private String causeIdentifiees;
  @Lob
  @Column(columnDefinition = "TEXT")
  private String solutionRetenues;
  private String responsableNomComplet;
  private UUID responsableId;
  private String responsableEmail;
  private String numeroTelephone;
  @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy")
  private LocalDate dateEcheance;
  /*
   * @OneToMany
   * private List<Fichier> fichiers;
   */
  @Enumerated(EnumType.STRING)
  private StatutEnum status;
  private String numeroNc;
  private String procEmetteur;
  private UUID nonConformeId;
  /**
   * Ce qui motive le plan : une non-conformité, un risque, une opportunité. Pour une non-conformité,
   * {@link #sourceId} vaut {@link #nonConformeId}, que le code existant lit toujours.
   */
  @Enumerated(EnumType.STRING)
  @Column(name = "type_source", length = 20)
  private com.qualiapproche.common.utils.OrigineDuPlan typeSource;
  private UUID sourceId;
  /** Référence lisible de la source (« R-2026-004 »), citée par les écrans et les courriels. */
  @Column(name = "source_reference", length = 100)
  private String sourceReference;
  @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy")
  private LocalDate dateTraitement;
  @Lob
  @Column(columnDefinition = "TEXT")
  private String observationRejet;
  @Lob
  @Column(columnDefinition = "TEXT")
  private String actionCorrective;
  /*
   * @ManyToOne
   * private Fichier docRejet;
   */
  @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy")
  private LocalDate dateRejet;
  @Column(columnDefinition = "TEXT")
  private String critereEfficacite;
  /** Ce que le responsable qualité a observé, confronté au critère ci-dessus. */
  @Lob
  @Column(columnDefinition = "TEXT")
  private String constatEfficacite;
  private UUID workflowId;
  private String workflowStatus;

  /** Le plan relève-t-il d'une non-conformité ? Vrai aussi pour un plan ancien sans origine. */
  public boolean releveDUneNonConformite() {
    return typeSource == null || typeSource == com.qualiapproche.common.utils.OrigineDuPlan.NC;
  }
}
