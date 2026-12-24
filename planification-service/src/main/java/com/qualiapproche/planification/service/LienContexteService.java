package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.CouvertureEnjeuDto;
import com.qualiapproche.planification.dto.CouvertureEnjeuxDto;
import com.qualiapproche.planification.dto.LienContexteDto;
import com.qualiapproche.planification.dto.LienSaisie;
import com.qualiapproche.planification.dto.PreremplissageContexteDto;
import com.qualiapproche.planification.dto.RetraitLienSaisie;
import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.ExigencePIRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.PartieInteresseeRef;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.OrientationEnjeu;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import com.qualiapproche.planification.enumeration.TypeContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.ExigencePIRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.PartieInteresseeRefRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LienContexteService {

    private final LienContexteRepository depot;
    private final EnjeuRefRepository enjeux;
    private final PartieInteresseeRefRepository parties;
    private final ExigencePIRefRepository exigences;
    private final RisqueRepository risques;
    private final Journal journal;
    private final OpportuniteRepository opportunites;
    private final AnnonceAuxEnjeux annonces;

    @Transactional
    public LienContexteDto lier(LienSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        if (saisie == null || saisie.elementType() == null || saisie.elementId() == null
                || saisie.typeContexte() == null || saisie.nature() == null) {
            throw refus("L'élément Risques, le contexte et la nature du lien sont obligatoires.");
        }
        Risque risque = saisie.elementType() == TypeElementRO.RISQUE
                ? risqueDeLaDirection(directionId, saisie.elementId()) : null;
        String justification = texte(saisie.justification());
        if (justification == null) {
            throw refus("La justification du lien est obligatoire.");
        }
        Resolution resolution = resoudre(directionId, saisie.typeContexte(), saisie.idExterne());
        if (existe(directionId, saisie, resolution)) {
            throw new BusinessException("Ce lien de contexte existe déjà.", HttpStatus.CONFLICT);
        }
        LienContexte lien = new LienContexte();
        lien.setDirectionId(directionId);
        lien.setElementType(saisie.elementType());
        lien.setElementId(saisie.elementId());
        lien.setNature(saisie.nature());
        lien.setJustification(justification);
        switch (resolution.type()) {
            case ENJEU -> lien.setEnjeuId(resolution.id());
            case PARTIE_INTERESSEE -> lien.setPartieInteresseeId(resolution.id());
            case EXIGENCE_PI -> lien.setExigencePiId(resolution.id());
            default -> throw new IllegalStateException("Type de contexte inconnu : " + resolution.type());
        }
        lien.valider();
        LienContexte cree = depot.save(lien);
        if (risque != null) {
            journal.action(objet(risque), ActionJournal.CREATION, "lienContexte", null,
                    resolution.type() + ":" + resolution.idExterne() + " — " + saisie.nature());
        }
        if (cree.getEnjeuId() != null) {
            annoncer(cree, risque);
        }
        return versDto(cree);
    }

    /** Le module des enjeux prévient si l'enjeu lié n'est pas jugé pertinent (RG-ENJ-076). */
    private void annoncer(LienContexte lien, Risque risque) {
        EnjeuRef enjeu = enjeux.findById(lien.getEnjeuId()).orElseThrow();
        if (risque != null) {
            annonces.lien(lien.getDirectionId(), enjeu, risque.getReference(), risque.getIntitule());
        } else {
            opportunites.findById(lien.getElementId())
                    .ifPresent(o -> annonces.lien(lien.getDirectionId(), enjeu, o.getReference(), o.getIntitule()));
        }
    }

    @Transactional(readOnly = true)
    public List<LienContexteDto> liens(TypeElementRO elementType, UUID elementId) {
        UUID directionId = DirectionCourante.exiger();
        if (elementType == TypeElementRO.RISQUE) {
            risqueDeLaDirection(directionId, elementId);
        }
        return depot.findAllByDirectionIdAndElementTypeAndElementIdAndObsoleteFalse(directionId, elementType, elementId)
                .stream().map(this::versDto).toList();
    }

    @Transactional
    public LienContexteDto retirer(UUID id, RetraitLienSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        LienContexte lien = depot.findById(id).filter(l -> directionId.equals(l.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Lien de contexte introuvable : " + id, HttpStatus.NOT_FOUND));
        String justification = texte(saisie == null ? null : saisie.justification());
        if (justification == null) {
            throw refus("La justification du retrait est obligatoire.");
        }
        if (lien.isObsolete()) {
            return versDto(lien);
        }
        lien.setObsolete(true);
        lien.setMotifObsolescence(justification);
        LienContexte retire = depot.save(lien);
        if (lien.getElementType() == TypeElementRO.RISQUE) {
            risques.findById(lien.getElementId()).ifPresent(r -> journal.action(objet(r), ActionJournal.DESACTIVATION,
                    "lienContexte:" + lien.getId(), null, justification));
        }
        return versDto(retire);
    }

    @Transactional(readOnly = true)
    public CouvertureEnjeuxDto couvertureEnjeux() {
        UUID directionId = DirectionCourante.exiger();
        List<CouvertureEnjeuDto> couverture = enjeux.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(directionId)
                .stream().map(e -> couverture(directionId, e)).toList();
        long nonCouverts = couverture.stream().filter(e -> !e.couvert()).count();
        long forts = couverture.stream()
                .filter(e -> !e.couvert() && e.importance() == ImportanceContexte.FORTE).count();
        return new CouvertureEnjeuxDto(couverture, nonCouverts, forts);
    }

    @Transactional(readOnly = true)
    public PreremplissageContexteDto preremplir(TypeContexte typeContexte, String idExterne, TypeElementRO elementType) {
        UUID directionId = DirectionCourante.exiger();
        Resolution resolution = resoudre(directionId, typeContexte, idExterne);
        TypeElementRO type = elementType;
        if (type == null && typeContexte == TypeContexte.ENJEU) {
            EnjeuRef enjeu = enjeux.findByDirectionIdAndIdExterne(directionId, resolution.idExterne())
                    .orElseThrow(() -> contexteIntrouvable(resolution.idExterne()));
            type = enjeu.getOrientation() == OrientationEnjeu.OPPORTUNITE
                    ? TypeElementRO.OPPORTUNITE : TypeElementRO.RISQUE;
        }
        if (type == null) {
            throw refus("Précisez s'il faut préremplir un risque ou une opportunité.");
        }
        return new PreremplissageContexteDto(type, typeContexte, resolution.idExterne(), resolution.libelle(),
                NatureLienContexte.A_L_ORIGINE, "Contexte à l'origine : " + resolution.libelle(),
                typeContexte == TypeContexte.ENJEU ? SourceIdentification.ENJEU : SourceIdentification.PARTIE_INTERESSEE);
    }

    private CouvertureEnjeuDto couverture(UUID directionId, EnjeuRef enjeu) {
        List<LienContexteDto> liens = depot.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(directionId, enjeu.getId())
                .stream().map(this::versDto).toList();
        return new CouvertureEnjeuDto(enjeu.getId(), enjeu.getIdExterne(), enjeu.getLibelle(), enjeu.getType(),
                enjeu.getOrientation(), enjeu.getImportance(), enjeu.getSource(), !liens.isEmpty(), liens);
    }

    private Resolution resoudre(UUID directionId, TypeContexte type, String idExterne) {
        String externe = texte(idExterne);
        if (type == null || externe == null) {
            throw refus("Le type et l'identifiant externe du contexte sont obligatoires.");
        }
        return switch (type) {
            case ENJEU -> {
                EnjeuRef ref = enjeux.findByDirectionIdAndIdExterne(directionId, externe)
                        .filter(e -> !e.isObsolete()).orElseThrow(() -> contexteIntrouvable(externe));
                yield new Resolution(type, ref.getId(), ref.getIdExterne(), ref.getLibelle());
            }
            case PARTIE_INTERESSEE -> {
                PartieInteresseeRef ref = parties.findByDirectionIdAndIdExterne(directionId, externe)
                        .filter(p -> !p.isObsolete()).orElseThrow(() -> contexteIntrouvable(externe));
                yield new Resolution(type, ref.getId(), ref.getIdExterne(), ref.getLibelle());
            }
            case EXIGENCE_PI -> {
                ExigencePIRef ref = exigences.findByDirectionIdAndIdExterne(directionId, externe)
                        .filter(e -> !e.isObsolete()).orElseThrow(() -> contexteIntrouvable(externe));
                yield new Resolution(type, ref.getId(), ref.getIdExterne(), ref.getLibelle());
            }
        };
    }

    private boolean existe(UUID directionId, LienSaisie saisie, Resolution resolution) {
        return switch (resolution.type()) {
            case ENJEU -> depot.existsByDirectionIdAndElementTypeAndElementIdAndEnjeuIdAndObsoleteFalse(
                    directionId, saisie.elementType(), saisie.elementId(), resolution.id());
            case PARTIE_INTERESSEE -> depot.existsByDirectionIdAndElementTypeAndElementIdAndPartieInteresseeIdAndObsoleteFalse(
                    directionId, saisie.elementType(), saisie.elementId(), resolution.id());
            case EXIGENCE_PI -> depot.existsByDirectionIdAndElementTypeAndElementIdAndExigencePiIdAndObsoleteFalse(
                    directionId, saisie.elementType(), saisie.elementId(), resolution.id());
        };
    }

    private LienContexteDto versDto(LienContexte lien) {
        if (lien.getEnjeuId() != null) {
            EnjeuRef ref = enjeux.findById(lien.getEnjeuId()).orElseThrow();
            return dto(lien, TypeContexte.ENJEU, ref.getIdExterne(), ref.getLibelle(), ref.getImportance(), null);
        }
        if (lien.getPartieInteresseeId() != null) {
            PartieInteresseeRef ref = parties.findById(lien.getPartieInteresseeId()).orElseThrow();
            return dto(lien, TypeContexte.PARTIE_INTERESSEE, ref.getIdExterne(), ref.getLibelle(), ref.getInfluence(), null);
        }
        ExigencePIRef ref = exigences.findById(lien.getExigencePiId()).orElseThrow();
        return dto(lien, TypeContexte.EXIGENCE_PI, ref.getIdExterne(), ref.getLibelle(), null, ref.getSatisfaite());
    }

    private static LienContexteDto dto(LienContexte lien, TypeContexte type, String externe, String libelle,
                                       ImportanceContexte importance, Boolean satisfaite) {
        return new LienContexteDto(lien.getId(), lien.getElementType(), lien.getElementId(), type, externe, libelle,
                importance, satisfaite, lien.getNature(), lien.getJustification(), lien.isObsolete(),
                lien.getMotifObsolescence());
    }

    private Risque risqueDeLaDirection(UUID directionId, UUID id) {
        return risques.findById(id).filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Risque introuvable : " + id, HttpStatus.NOT_FOUND));
    }

    private static Journal.Objet objet(Risque risque) {
        return new Journal.Objet(TypeElementRO.RISQUE.name(), risque.getId(), risque.getReference(),
                risque.getProcessusId(), risque.getDirectionId());
    }

    private static BusinessException contexteIntrouvable(String idExterne) {
        return new BusinessException("Aucun élément actif du contexte ne porte l'identifiant : " + idExterne,
                HttpStatus.NOT_FOUND);
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }

    private record Resolution(TypeContexte type, UUID id, String idExterne, String libelle) {
    }
}
