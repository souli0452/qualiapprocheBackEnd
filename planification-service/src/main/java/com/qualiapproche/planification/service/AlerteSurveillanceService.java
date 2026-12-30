package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.dto.AlerteSurveillanceDto;
import com.qualiapproche.planification.dto.ClassementSaisie;
import com.qualiapproche.planification.dto.OuvertureAlerte;
import com.qualiapproche.planification.dto.ReouvertureRisqueDemandee;
import com.qualiapproche.planification.entities.AlerteSurveillance;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.StatutAlerteSurveillance;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.AlerteSurveillanceRepository;
import com.qualiapproche.planification.repository.AlerteSurveillanceSpecification;
import com.qualiapproche.planification.repository.RisqueRepository;
import com.qualiapproche.planification.utils.PermissionsRisques;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AlerteSurveillanceService {

    private final AlerteSurveillanceRepository depot;
    private final RisqueRepository risques;
    private final Cloche cloche;
    private final Journal journal;
    private final PermissionChecker perm;
    private final ApplicationEventPublisher evenements;

    @Transactional
    public AlerteSurveillance ouvrir(OuvertureAlerte commande) {
        AlerteSurveillance existante = depot.findByCleUnicite(commande.cleUnicite()).orElse(null);
        if (existante != null) {
            return existante;
        }
        Risque risque = risqueDe(commande);
        AlerteSurveillance alerte = new AlerteSurveillance();
        alerte.setDirectionId(commande.directionId());
        alerte.setNature(commande.nature());
        alerte.setElementType(commande.elementType());
        alerte.setElementId(commande.elementId());
        alerte.setSource(commande.source());
        alerte.setDetail(commande.detail());
        alerte.setCleUnicite(commande.cleUnicite());
        alerte.setResponsableId(risque == null ? null : risque.getResponsableId());
        AlerteSurveillance ouverte = depot.save(alerte);
        if (risque != null) {
            journaliser(risque, ouverte, "alerte", ouverte.getNature() + " — " + ouverte.getDetail());
            notifier(risque, ouverte, commande.gravite());
        }
        return ouverte;
    }

    @Transactional(readOnly = true)
    public Page<AlerteSurveillanceDto> ouvertes(Pageable pageable) {
        UUID directionId = DirectionCourante.exiger();
        Page<AlerteSurveillance> page = depot.findAll(
                AlerteSurveillanceSpecification.de(directionId, StatutAlerteSurveillance.OUVERTE),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));
        return page.map(AlerteSurveillanceDto::de);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("createdAt", "nature", "source");

    @Transactional
    public AlerteSurveillanceDto classer(UUID id, ClassementSaisie saisie) {
        AlerteSurveillance alerte = deLaDirection(id);
        exigerOuverte(alerte);
        exigerResponsableOuGestionnaire(alerte);
        String justification = texte(saisie == null ? null : saisie.justification());
        if (justification == null) {
            throw new BusinessException("La justification du classement est obligatoire.", HttpStatus.BAD_REQUEST);
        }
        alerte.setStatut(StatutAlerteSurveillance.CLASSEE);
        alerte.setClassementMotif(justification);
        alerte.setClasseLe(Instant.now());
        alerte.setClassePar(SecurityUtils.getCurrentUserId());
        AlerteSurveillance classee = depot.save(alerte);
        tracerDecision(classee, "classement", justification);
        return AlerteSurveillanceDto.de(classee);
    }

    @Transactional
    public AlerteSurveillanceDto demanderReevaluation(UUID id) {
        AlerteSurveillance alerte = deLaDirection(id);
        exigerOuverte(alerte);
        exigerResponsableOuGestionnaire(alerte);
        if (alerte.getElementType() != TypeElementRO.RISQUE) {
            throw new BusinessException("La réouverture automatique ne concerne qu'un risque.", HttpStatus.CONFLICT);
        }
        String motif = "Alerte " + alerte.getNature() + " — " + alerte.getDetail();
        alerte.setStatut(StatutAlerteSurveillance.REEVALUATION_DEMANDEE);
        alerte.setClassementMotif(motif);
        alerte.setClasseLe(Instant.now());
        alerte.setClassePar(SecurityUtils.getCurrentUserId());
        AlerteSurveillance demandee = depot.save(alerte);
        tracerDecision(demandee, "réévaluation", motif);
        evenements.publishEvent(new ReouvertureRisqueDemandee(demandee.getId(), demandee.getElementId(),
                demandee.getDirectionId(), motif));
        return AlerteSurveillanceDto.de(demandee);
    }

    private Risque risqueDe(OuvertureAlerte commande) {
        if (commande.elementType() != TypeElementRO.RISQUE) {
            return null;
        }
        return risques.findById(commande.elementId())
                .filter(r -> commande.directionId().equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Le risque de l'alerte est introuvable.", HttpStatus.NOT_FOUND));
    }

    private AlerteSurveillance deLaDirection(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id).filter(a -> directionId.equals(a.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Alerte introuvable : " + id, HttpStatus.NOT_FOUND));
    }

    private void exigerResponsableOuGestionnaire(AlerteSurveillance alerte) {
        String moi = SecurityUtils.getCurrentUserId();
        if ((moi == null || !Objects.equals(moi, alerte.getResponsableId()))
                && !perm.detient(PermissionsRisques.GESTION)) {
            throw new BusinessException("Seuls le responsable du risque et le gestionnaire traitent cette alerte.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private static void exigerOuverte(AlerteSurveillance alerte) {
        if (alerte.getStatut() != StatutAlerteSurveillance.OUVERTE) {
            throw new BusinessException("Cette alerte est déjà traitée.", HttpStatus.CONFLICT);
        }
    }

    private void notifier(Risque risque, AlerteSurveillance alerte, GraviteNotification gravite) {
        if (alerte.getResponsableId() == null || alerte.getResponsableId().isBlank()) {
            return;
        }
        cloche.sonner(Cloche.Source.RISQUE, alerte.getResponsableId(), alerte.getCleUnicite(), alerte.getNature().name(),
                "Surveillance du risque " + risque.getReference(), alerte.getDetail(), risque.getProcessusId(),
                risque.getId().toString(), TypeElementRO.RISQUE.name(),
                gravite == null ? GraviteNotification.ATTENTION : gravite);
    }

    private void tracerDecision(AlerteSurveillance alerte, String champ, String valeur) {
        if (alerte.getElementType() == TypeElementRO.RISQUE) {
            risques.findById(alerte.getElementId())
                    .filter(r -> alerte.getDirectionId().equals(r.getDirectionId()))
                    .ifPresent(r -> journaliser(r, alerte, champ, valeur));
        }
    }

    private void journaliser(Risque risque, AlerteSurveillance alerte, String champ, String valeur) {
        journal.action(new Journal.Objet(TypeElementRO.RISQUE.name(), risque.getId(), risque.getReference(),
                risque.getProcessusId(), risque.getDirectionId()), ActionJournal.MODIFICATION,
                champ + ":" + alerte.getId(), null, valeur);
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }
}
