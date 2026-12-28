package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.dto.LienEnjeuDto;
import com.qualiapproche.contexte.dto.LienEnjeuSaisie;
import com.qualiapproche.contexte.dto.LienRODto;
import com.qualiapproche.contexte.dto.LienROSaisie;
import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.LienEnjeu;
import com.qualiapproche.contexte.entities.LienRO;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.LienEnjeuRepository;
import com.qualiapproche.contexte.repository.LienRORepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Les liens d'une partie intéressée avec les enjeux, les risques et les opportunités, vérifiés à leur registre. */
@Service
@RequiredArgsConstructor
public class LienPIService {

    private final LienEnjeuRepository lienEnjeuRepo;
    private final LienRORepository lienRORepo;
    private final AccesAuxPartiesInteressees acces;
    private final AccesAuxEnjeux enjeux;
    private final CategorieRepository categories;
    private final LiensAvecLesRisques risques;
    private final Journal journal;

    @Transactional(readOnly = true)
    public List<LienEnjeuDto> liensEnjeux(UUID partieInteresseeId) {
        UUID dir = DirectionCourante.exiger();
        acces.exiger(partieInteresseeId);
        return lienEnjeuRepo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, dir)
                .stream().map(LienEnjeuDto::de).toList();
    }

    @Transactional
    public LienEnjeuDto lierEnjeu(LienEnjeuSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = acces.exiger(saisie.partieInteresseeId());
        Enjeu enjeu = enjeux.exiger(saisie.enjeuId());
        if (enjeu.isArchive()) {
            throw Saisie.conflit("L'enjeu " + enjeu.getReference() + " est archivé : il ne se lie plus.");
        }
        if (lienEnjeuRepo.existsByPartieInteresseeIdAndEnjeuIdAndDirectionId(
                saisie.partieInteresseeId(), saisie.enjeuId(), dir)) {
            throw new BusinessException("Ce lien PI-enjeu existe déjà", HttpStatus.CONFLICT);
        }
        LienEnjeu lien = LienEnjeu.builder()
                .partieInteresseeId(saisie.partieInteresseeId())
                .enjeuId(saisie.enjeuId())
                // Repris de l'enjeu, jamais de la saisie ; confidentiel, il ne sort que par sa référence.
                .enjeuLibelle(enjeu.isConfidentiel() ? enjeu.getReference() : enjeu.getIntitule())
                .enjeuCategorie(enjeu.isConfidentiel() ? null : categorie(enjeu))
                .nature(saisie.nature())
                .impact(saisie.impact())
                .actif(true)
                .build();
        LienEnjeu lie = lienEnjeuRepo.save(lien);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.MODIFICATION, "lien.enjeu", null, enjeu.getReference());
        return LienEnjeuDto.de(lie);
    }

    @Transactional
    public void supprimerLienEnjeu(UUID id) {
        UUID dir = DirectionCourante.exiger();
        LienEnjeu lien = lienEnjeuRepo.findById(id)
                .filter(l -> dir.equals(l.getDirectionId())).filter(l -> acces.voit(l.getPartieInteresseeId()))
                .orElseThrow(() -> new BusinessException("Lien PI-enjeu introuvable", HttpStatus.NOT_FOUND));
        lienEnjeuRepo.delete(lien);
        journal.action(acces.objetDe(lien.getPartieInteresseeId()), ActionJournal.MODIFICATION, "lien.enjeu", lien.getEnjeuLibelle(), null);
    }

    private String categorie(Enjeu enjeu) {
        return enjeu.getCategorieId() == null ? null
                : categories.findById(enjeu.getCategorieId()).map(Categorie::getLibelle).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<LienRODto> liensRO(UUID partieInteresseeId) {
        UUID dir = DirectionCourante.exiger();
        acces.exiger(partieInteresseeId);
        return lienRORepo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, dir)
                .stream().map(LienRODto::de).toList();
    }

    @Transactional
    public LienRODto lierRO(LienROSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = acces.exiger(saisie.partieInteresseeId());
        TypeElementLie type = type(saisie.typeRO());
        String element = risques.exigerElement(type, saisie.risqueOpportuniteId(), dir);
        if (lienRORepo.existsByPartieInteresseeIdAndRisqueOpportuniteIdAndDirectionId(
                saisie.partieInteresseeId(), saisie.risqueOpportuniteId(), dir)) {
            throw new BusinessException("Ce lien PI-risque/opportunité existe déjà", HttpStatus.CONFLICT);
        }
        LienRO lien = LienRO.builder()
                .partieInteresseeId(saisie.partieInteresseeId())
                .risqueOpportuniteId(saisie.risqueOpportuniteId())
                .typeRO(type.name())
                .descriptionLien(saisie.descriptionLien())
                .actif(true)
                .build();
        LienRO lie = lienRORepo.save(lien);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.MODIFICATION, champ(lie), null, element);
        return LienRODto.de(lie);
    }

    @Transactional
    public void supprimerLienRO(UUID id) {
        UUID dir = DirectionCourante.exiger();
        LienRO lien = lienRORepo.findById(id)
                .filter(l -> dir.equals(l.getDirectionId())).filter(l -> acces.voit(l.getPartieInteresseeId()))
                .orElseThrow(() -> new BusinessException("Lien PI-risque/opportunité introuvable", HttpStatus.NOT_FOUND));
        lienRORepo.delete(lien);
        journal.action(acces.objetDe(lien.getPartieInteresseeId()), ActionJournal.MODIFICATION, champ(lien),
                lien.getRisqueOpportuniteId(), null);
    }

    private static String champ(LienRO lien) {
        return lien.getTypeRO() == null ? "lien" : "lien." + lien.getTypeRO().toLowerCase(Locale.ROOT);
    }

    private static TypeElementLie type(String saisi) {
        return Arrays.stream(TypeElementLie.values()).filter(t -> t.name().equalsIgnoreCase(Saisie.texte(saisi))).findFirst()
                .orElseThrow(() -> Saisie.refus("Précisez si le lien porte sur un risque ou sur une opportunité."));
    }
}
