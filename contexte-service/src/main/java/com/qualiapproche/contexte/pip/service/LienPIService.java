package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.LienEnjeuDto;
import com.qualiapproche.contexte.pip.dto.LienEnjeuSaisie;
import com.qualiapproche.contexte.pip.dto.LienRODto;
import com.qualiapproche.contexte.pip.dto.LienROSaisie;
import com.qualiapproche.contexte.pip.entities.LienEnjeu;
import com.qualiapproche.contexte.pip.entities.LienRO;
import com.qualiapproche.contexte.pip.repository.LienEnjeuRepository;
import com.qualiapproche.contexte.pip.repository.LienRORepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class LienPIService {

    private final LienEnjeuRepository lienEnjeuRepo;
    private final LienRORepository lienRORepo;
    private final PartieInteresseeRepository piRepo;

    public LienPIService(LienEnjeuRepository lienEnjeuRepo, LienRORepository lienRORepo,
                         PartieInteresseeRepository piRepo) {
        this.lienEnjeuRepo = lienEnjeuRepo;
        this.lienRORepo = lienRORepo;
        this.piRepo = piRepo;
    }

    @Transactional(readOnly = true)
    public List<LienEnjeuDto> liensEnjeux(UUID partieInteresseeId) {
        UUID dir = DirectionCourante.exiger();
        return lienEnjeuRepo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, dir)
                .stream().map(LienEnjeuDto::de).toList();
    }

    @Transactional
    public LienEnjeuDto lierEnjeu(LienEnjeuSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        // L11 — vérifier que la PI appartient bien à la direction courante
        piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        if (lienEnjeuRepo.existsByPartieInteresseeIdAndEnjeuIdAndDirectionId(
                saisie.partieInteresseeId(), saisie.enjeuId(), dir)) {
            throw new BusinessException("Ce lien PI-enjeu existe déjà", HttpStatus.CONFLICT);
        }
        LienEnjeu lien = LienEnjeu.builder()
                .partieInteresseeId(saisie.partieInteresseeId())
                .enjeuId(saisie.enjeuId())
                .enjeuLibelle(saisie.enjeuLibelle())
                .enjeuCategorie(saisie.enjeuCategorie())
                .nature(saisie.nature())
                .impact(saisie.impact())
                .actif(true)
                .build();
        return LienEnjeuDto.de(lienEnjeuRepo.save(lien));
    }

    @Transactional
    public void supprimerLienEnjeu(UUID id) {
        UUID dir = DirectionCourante.exiger();
        LienEnjeu lien = lienEnjeuRepo.findById(id)
                .filter(l -> dir.equals(l.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Lien PI-enjeu introuvable", HttpStatus.NOT_FOUND));
        lienEnjeuRepo.delete(lien);
    }

    @Transactional(readOnly = true)
    public List<LienRODto> liensRO(UUID partieInteresseeId) {
        UUID dir = DirectionCourante.exiger();
        return lienRORepo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, dir)
                .stream().map(LienRODto::de).toList();
    }

    @Transactional
    public LienRODto lierRO(LienROSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        // L11 — vérifier que la PI appartient bien à la direction courante
        piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        if (lienRORepo.existsByPartieInteresseeIdAndRisqueOpportuniteIdAndDirectionId(
                saisie.partieInteresseeId(), saisie.risqueOpportuniteId(), dir)) {
            throw new BusinessException("Ce lien PI-risque/opportunité existe déjà", HttpStatus.CONFLICT);
        }
        LienRO lien = LienRO.builder()
                .partieInteresseeId(saisie.partieInteresseeId())
                .risqueOpportuniteId(saisie.risqueOpportuniteId())
                .typeRO(saisie.typeRO())
                .descriptionLien(saisie.descriptionLien())
                .actif(true)
                .build();
        return LienRODto.de(lienRORepo.save(lien));
    }

    @Transactional
    public void supprimerLienRO(UUID id) {
        UUID dir = DirectionCourante.exiger();
        LienRO lien = lienRORepo.findById(id)
                .filter(l -> dir.equals(l.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Lien PI-risque/opportunité introuvable", HttpStatus.NOT_FOUND));
        lienRORepo.delete(lien);
    }
}
