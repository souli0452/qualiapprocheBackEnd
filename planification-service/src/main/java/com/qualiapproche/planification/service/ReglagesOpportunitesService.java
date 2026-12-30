package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.entities.ReglagesOpportunites;
import com.qualiapproche.planification.repository.ReglagesOpportunitesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Les critères des opportunités, une ligne par direction, valeurs livrées par défaut. */
@Service
@RequiredArgsConstructor
public class ReglagesOpportunitesService {

    private final ReglagesOpportunitesRepository depot;

    /** Les réglages de la direction : ceux en base, sinon les valeurs livrées. */
    @Transactional(readOnly = true)
    public ReglagesOpportunites lire() {
        return depot.findByDirectionId(DirectionCourante.exiger()).orElseGet(ReglagesOpportunites::new);
    }

    @Transactional
    public ReglagesOpportunites enregistrer(ReglagesOpportunites saisie) {
        UUID directionId = DirectionCourante.exiger();
        ReglagesOpportunites reglages = depot.findByDirectionId(directionId)
                .orElseGet(() -> {
                    ReglagesOpportunites nouveaux = new ReglagesOpportunites();
                    nouveaux.setDirectionId(directionId);
                    return nouveaux;
                });
        if (saisie != null) {
            reglages.setEchellePotentiel(exigerEchelle(saisie.getEchellePotentiel(), "Potentiel"));
            reglages.setEchelleFaisabilite(exigerEchelle(saisie.getEchelleFaisabilite(), "Faisabilité"));
            reglages.setEchelleInteret(exigerEchelle(saisie.getEchelleInteret(), "Intérêt stratégique"));
            if (saisie.getSeuilAEtudier() < 0 || saisie.getSeuilPrioritaire() < 0) {
                throw new BusinessException("Les seuils de priorité ne sont pas négatifs.",
                        HttpStatus.BAD_REQUEST);
            }
            if (saisie.getSeuilPrioritaire() <= saisie.getSeuilAEtudier()) {
                throw new BusinessException("Le seuil « Prioritaire » dépasse le seuil « À étudier ».",
                        HttpStatus.BAD_REQUEST);
            }
            reglages.setSeuilAEtudier(saisie.getSeuilAEtudier());
            reglages.setSeuilPrioritaire(saisie.getSeuilPrioritaire());
        }
        return depot.save(reglages);
    }

    /** Une échelle se saisit entière : au moins deux libellés, sans vide. */
    private static List<String> exigerEchelle(List<String> libelles, String nom) {
        if (libelles == null || libelles.size() < 2) {
            throw new BusinessException("L'échelle « " + nom + " » compte au moins deux niveaux.",
                    HttpStatus.BAD_REQUEST);
        }
        List<String> retenus = libelles.stream()
                .map(l -> l == null || l.isBlank() ? null : l.strip())
                .toList();
        if (retenus.stream().anyMatch(l -> l == null)) {
            throw new BusinessException("L'échelle « " + nom + " » ne comporte pas de niveau sans libellé.",
                    HttpStatus.BAD_REQUEST);
        }
        return List.copyOf(retenus);
    }
}
