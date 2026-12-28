package com.qualiapproche.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.qualiapproche.evaluation.enumeration.RoleVisa;
import com.qualiapproche.evaluation.enumeration.StatutSignature;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(NON_NULL)
public class SignatureDto {
    private UUID id;
    private UUID auditId;
    @NotBlank
    private String signataireId;
    private String fonctionSignataire;
    private int ordre;
    private StatutSignature statut;
    private LocalDateTime dateSignature;
    private String motifRefus;
    private RoleVisa role;
    /** « Approuvé par » : le libellé du rôle, pour l'écran. */
    private String roleLibelle;
    private LocalDateTime remplaceLe;
    private String remplacePar;
    /** En réponse à la pose du circuit ou à un remplacement : un cumul de rôles à signaler, sans le refuser. */
    private String avertissement;
}
