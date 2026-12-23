package com.qualiapproche.planification.service;

import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.IndicateurSuiviDto;
import com.qualiapproche.planification.dto.IndicateurSuiviSaisie;
import com.qualiapproche.planification.dto.MesureDto;
import com.qualiapproche.planification.dto.MesureSaisie;
import com.qualiapproche.planification.dto.OuvertureAlerte;
import com.qualiapproche.planification.entities.IndicateurSuivi;
import com.qualiapproche.planification.entities.MesureIndicateur;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.NatureIndicateur;
import com.qualiapproche.planification.enumeration.NiveauMesure;
import com.qualiapproche.planification.enumeration.SensSeuil;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.IndicateurSuiviRepository;
import com.qualiapproche.planification.repository.MesureIndicateurRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SurveillanceKriService {

    private final IndicateurSuiviRepository depot;
    private final MesureIndicateurRepository mesures;
    private final RisqueRepository risques;
    private final AlerteSurveillanceService alertes;
    private final CircuitDesRisques circuit;

    @Transactional
    public IndicateurSuiviDto creer(UUID risqueId, IndicateurSuiviSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        risqueDeLaDirection(directionId, risqueId);
        IndicateurSuivi indicateur = new IndicateurSuivi();
        indicateur.setDirectionId(directionId);
        indicateur.setRisqueId(risqueId);
        recopier(saisie, indicateur);
        indicateur.setActif(true);
        indicateur.setProchaineMesureDue(saisie.datePremiereMesure() == null
                ? indicateur.getFrequence().prochaine(LocalDate.now()) : saisie.datePremiereMesure());
        IndicateurSuivi cree = depot.save(indicateur);
        return IndicateurSuiviDto.de(cree, null);
    }

    @Transactional
    public IndicateurSuiviDto modifier(UUID id, IndicateurSuiviSaisie saisie) {
        IndicateurSuivi indicateur = deLaDirection(id);
        recopier(saisie, indicateur);
        if (saisie.datePremiereMesure() != null) {
            indicateur.setProchaineMesureDue(saisie.datePremiereMesure());
        }
        IndicateurSuivi modifie = depot.save(indicateur);
        return IndicateurSuiviDto.de(modifie, mesures.findFirstByIndicateurIdOrderByDateMesureDesc(id));
    }

    @Transactional(readOnly = true)
    public List<IndicateurSuiviDto> indicateurs(UUID risqueId) {
        UUID directionId = DirectionCourante.exiger();
        risqueDeLaDirection(directionId, risqueId);
        return depot.findAllByDirectionIdAndRisqueIdOrderByLibelle(directionId, risqueId).stream()
                .map(i -> IndicateurSuiviDto.de(i, mesures.findFirstByIndicateurIdOrderByDateMesureDesc(i.getId())))
                .toList();
    }

    @Transactional
    public IndicateurSuiviDto desactiver(UUID id) {
        IndicateurSuivi indicateur = deLaDirection(id);
        indicateur.setActif(false);
        IndicateurSuivi desactive = depot.save(indicateur);
        return IndicateurSuiviDto.de(desactive, mesures.findFirstByIndicateurIdOrderByDateMesureDesc(id));
    }

    @Transactional
    public MesureDto mesurer(UUID id, MesureSaisie saisie) {
        IndicateurSuivi indicateur = deLaDirection(id);
        if (!indicateur.isActif()) {
            throw new BusinessException("Un indicateur désactivé ne reçoit plus de mesure.", HttpStatus.CONFLICT);
        }
        if (saisie == null || saisie.dateMesure() == null || saisie.valeur() == null) {
            throw refus("La date et la valeur de la mesure sont obligatoires.");
        }
        if (mesures.existsByIndicateurIdAndDateMesure(id, saisie.dateMesure())) {
            throw new BusinessException("Une mesure existe déjà pour cet indicateur à cette date.", HttpStatus.CONFLICT);
        }
        MesureIndicateur mesure = new MesureIndicateur();
        mesure.setDirectionId(indicateur.getDirectionId());
        mesure.setIndicateurId(id);
        mesure.setDateMesure(saisie.dateMesure());
        mesure.setValeur(saisie.valeur());
        mesure.setCommentaire(texte(saisie.commentaire()));
        mesure.setNiveau(indicateur.evaluer(saisie.valeur()));
        MesureIndicateur enregistree = mesures.save(mesure);
        indicateur.setProchaineMesureDue(indicateur.getFrequence().prochaine(saisie.dateMesure()));
        depot.save(indicateur);
        if (indicateur.getNature() == NatureIndicateur.KRI && enregistree.getNiveau() != NiveauMesure.NORMAL) {
            ouvrirAlerteSeuil(indicateur, enregistree);
        }
        return MesureDto.de(enregistree, indicateur);
    }

    @Transactional(readOnly = true)
    public List<MesureDto> historique(UUID id) {
        IndicateurSuivi indicateur = deLaDirection(id);
        return mesures.findAllByIndicateurIdOrderByDateMesureDesc(id).stream()
                .map(m -> MesureDto.de(m, indicateur)).toList();
    }

    @Transactional(readOnly = true)
    public List<IndicateurSuivi> indicateursDus(LocalDate jour) {
        return depot.findAllByActifTrueAndProchaineMesureDueLessThanEqual(jour);
    }

    @Transactional
    public void rappelerMesureDue(UUID id, LocalDate jour) {
        IndicateurSuivi indicateur = depot.findById(id).orElse(null);
        if (indicateur == null || !indicateur.isActif() || indicateur.getProchaineMesureDue() == null
                || indicateur.getProchaineMesureDue().isAfter(jour)) {
            return;
        }
        Risque risque = risques.findById(indicateur.getRisqueId()).orElse(null);
        if (risque == null) {
            return;
        }
        String echeance = indicateur.getProchaineMesureDue().toString();
        alertes.ouvrir(new OuvertureAlerte(risque.getDirectionId(), NatureAlerte.KRI_MESURE_DUE, TypeElementRO.RISQUE,
                risque.getId(), "KRI:" + indicateur.getId(),
                "Mesure due depuis le " + echeance + " pour « " + indicateur.getLibelle() + " ».",
                "KRI_MESURE_DUE:" + indicateur.getId() + ":" + echeance, GraviteNotification.ATTENTION));
    }

    private void ouvrirAlerteSeuil(IndicateurSuivi indicateur, MesureIndicateur mesure) {
        boolean critique = mesure.getNiveau() == NiveauMesure.CRITIQUE;
        BigDecimal seuil = critique ? indicateur.getSeuilCritique() : indicateur.getSeuilAlerte();
        String constat = "Le KRI « " + indicateur.getLibelle() + " » vaut " + mesure.getValeur()
                + (indicateur.getUnite() == null ? "" : " " + indicateur.getUnite())
                + " et franchit le seuil " + (critique ? "critique " : "d'alerte ") + seuil.toPlainString() + ".";
        alertes.ouvrir(new OuvertureAlerte(indicateur.getDirectionId(),
                critique ? NatureAlerte.KRI_SEUIL_CRITIQUE : NatureAlerte.KRI_SEUIL_ALERTE,
                TypeElementRO.RISQUE, indicateur.getRisqueId(), "KRI:" + indicateur.getId(),
                constat,
                "KRI_MESURE:" + mesure.getId(), critique ? GraviteNotification.URGENT : GraviteNotification.ATTENTION));
        circuit.alerterSurIndicateur(indicateur.getRisqueId(), constat);
    }

    private void recopier(IndicateurSuiviSaisie saisie, IndicateurSuivi indicateur) {
        if (saisie == null || saisie.nature() == null || saisie.sensSeuil() == null || saisie.frequence() == null
                || saisie.seuilAlerte() == null || saisie.seuilCritique() == null) {
            throw refus("La nature, la fréquence, le sens et les deux seuils de l'indicateur sont obligatoires.");
        }
        String libelle = texte(saisie.libelle());
        if (libelle == null) {
            throw refus("Le libellé de l'indicateur est obligatoire.");
        }
        if ((saisie.sensSeuil() == SensSeuil.HAUT_RISQUE
                && saisie.seuilAlerte().compareTo(saisie.seuilCritique()) >= 0)
                || (saisie.sensSeuil() == SensSeuil.BAS_RISQUE
                && saisie.seuilAlerte().compareTo(saisie.seuilCritique()) <= 0)) {
            throw refus("Le seuil d'alerte doit précéder le seuil critique dans le sens de surveillance choisi.");
        }
        indicateur.setNature(saisie.nature());
        indicateur.setLibelle(libelle);
        indicateur.setUnite(texte(saisie.unite()));
        indicateur.setSeuilAlerte(saisie.seuilAlerte());
        indicateur.setSeuilCritique(saisie.seuilCritique());
        indicateur.setSensSeuil(saisie.sensSeuil());
        indicateur.setFrequence(saisie.frequence());
        indicateur.setValeurBase(saisie.valeurBase());
        indicateur.setValeurCible(saisie.valeurCible());
    }

    private IndicateurSuivi deLaDirection(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id).filter(i -> directionId.equals(i.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Indicateur introuvable : " + id, HttpStatus.NOT_FOUND));
    }

    private void risqueDeLaDirection(UUID directionId, UUID risqueId) {
        risques.findById(risqueId).filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Risque introuvable : " + risqueId, HttpStatus.NOT_FOUND));
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
