package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.dto.MoyenMaitriseDto;
import com.qualiapproche.planification.dto.MoyenMaitriseSaisie;
import com.qualiapproche.planification.entities.MoyenMaitrise;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.EfficaciteMoyen;
import com.qualiapproche.planification.enumeration.Fonctionnalite;
import com.qualiapproche.planification.repository.MoyenMaitriseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Les moyens de maîtrise existants d'un risque (US-12, UC-06 étape 4). Se lisent avec la fiche ;
 * se modifient par ceux qui modifient la fiche, tant qu'elle n'est ni close, ni rejetée, ni
 * archivée, et seulement quand la fonctionnalité est active. Chaque changement passe au journal
 * du risque.
 */
@Service
@RequiredArgsConstructor
public class MoyenMaitriseService {

    private static final int TEXTE_COURT_MAX = 255;

    private final RisqueService risques;
    private final MoyenMaitriseRepository depot;
    private final Journal journal;
    private final ReglagesRisquesService reglages;

    @Transactional(readOnly = true)
    public List<MoyenMaitriseDto> duRisque(UUID risqueId) {
        Risque risque = risques.deLaDirection(risqueId);
        return depot.findAllByRisqueIdOrderByCreatedAtAsc(risque.getId()).stream().map(MoyenMaitriseDto::de).toList();
    }

    @Transactional
    public MoyenMaitriseDto ajouter(UUID risqueId, MoyenMaitriseSaisie saisie) {
        reglages.exiger(Fonctionnalite.MOYENS_MAITRISE);
        Risque risque = risques.deLaDirection(risqueId);
        risques.exigerDePouvoirModifier(risque);
        MoyenMaitrise moyen = new MoyenMaitrise();
        moyen.setRisqueId(risque.getId());
        moyen.setDirectionId(risque.getDirectionId());
        recopier(saisie, moyen);
        MoyenMaitrise ajoute = depot.save(moyen);
        journal.action(RisqueService.objet(risque), ActionJournal.MODIFICATION, "moyenMaitrise", null,
                ajoute.getIntitule() + " (" + ajoute.getEfficacite().libelle() + ")");
        return MoyenMaitriseDto.de(ajoute);
    }

    @Transactional
    public MoyenMaitriseDto modifier(UUID risqueId, UUID id, MoyenMaitriseSaisie saisie) {
        reglages.exiger(Fonctionnalite.MOYENS_MAITRISE);
        Risque risque = risques.deLaDirection(risqueId);
        risques.exigerDePouvoirModifier(risque);
        MoyenMaitrise moyen = duRisque(risque, id);
        String avant = moyen.getIntitule() + " (" + moyen.getEfficacite().libelle() + ")";
        recopier(saisie, moyen);
        MoyenMaitrise modifie = depot.save(moyen);
        String apres = modifie.getIntitule() + " (" + modifie.getEfficacite().libelle() + ")";
        if (!avant.equals(apres)) {
            journal.action(RisqueService.objet(risque), ActionJournal.MODIFICATION, "moyenMaitrise", avant, apres);
        }
        return MoyenMaitriseDto.de(modifie);
    }

    @Transactional
    public void retirer(UUID risqueId, UUID id) {
        reglages.exiger(Fonctionnalite.MOYENS_MAITRISE);
        Risque risque = risques.deLaDirection(risqueId);
        risques.exigerDePouvoirModifier(risque);
        MoyenMaitrise moyen = duRisque(risque, id);
        depot.delete(moyen);
        journal.action(RisqueService.objet(risque), ActionJournal.MODIFICATION, "moyenMaitrise",
                moyen.getIntitule(), null);
    }

    private MoyenMaitrise duRisque(Risque risque, UUID id) {
        return depot.findById(id).filter(m -> risque.getId().equals(m.getRisqueId()))
                .orElseThrow(() -> new BusinessException("Ce moyen de maîtrise n'appartient pas au risque "
                        + risque.getReference() + ".", HttpStatus.NOT_FOUND));
    }

    private static void recopier(MoyenMaitriseSaisie saisie, MoyenMaitrise cible) {
        if (saisie == null || texte(saisie.intitule()) == null) {
            throw refus("L'intitulé du moyen de maîtrise est obligatoire.");
        }
        if (saisie.type() == null) {
            throw refus("Précisez s'il s'agit d'un moyen de prévention, de protection ou de détection.");
        }
        cible.setIntitule(borne(texte(saisie.intitule()), "L'intitulé"));
        cible.setType(saisie.type());
        cible.setEfficacite(saisie.efficacite() == null ? EfficaciteMoyen.NON_EVALUEE : saisie.efficacite());
        cible.setDocumentReference(borne(texte(saisie.documentReference()), "Le document de référence"));
        cible.setDescription(texte(saisie.description()));
    }

    private static String borne(String valeur, String champ) {
        if (valeur != null && valeur.length() > TEXTE_COURT_MAX) {
            throw refus(champ + " tient en " + TEXTE_COURT_MAX + " caractères.");
        }
        return valeur;
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
