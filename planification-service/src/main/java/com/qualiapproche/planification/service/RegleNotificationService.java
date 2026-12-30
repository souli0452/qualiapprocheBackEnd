package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.RegleNotification;
import com.qualiapproche.planification.repository.RegleNotificationRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * Les règles de notification du module Risques. Le catalogue N1 à N11 de la conception
 * fonctionnelle est livré à la première lecture ; l'administrateur le complète, le réduit ou
 * bascule chaque règle.
 */
@Service
public class RegleNotificationService extends ParametrageSimpleService<RegleNotification> {

    /** Le catalogue livré : code, événement, délai en jours, destinataires. */
    static final List<Catalogue> LIVREES = List.of(
            new Catalogue("N1", "Réévaluation à échéance — J-15", 15, "Responsable de risque, Pilote du processus"),
            new Catalogue("N2", "Réévaluation dépassée", 0, "Responsable de risque, Responsable management des risques"),
            new Catalogue("N3", "Action de traitement en retard", 0, "Responsable d'action, Pilote du processus"),
            new Catalogue("N4", "Risque Critique identifié", 0, "Direction générale, Responsable qualité"),
            new Catalogue("N5", "Dépassement d'un seuil KRI", 0, "Responsable de risque"),
            new Catalogue("N6", "NC ou constat d'audit lié à un risque", 0,
                    "Responsable de risque, Responsable management des risques"),
            new Catalogue("N7", "Évolution d'un enjeu lié (importance, tendance, effet)", 0, "Responsable de risque"),
            new Catalogue("N8", "Exigence d'une partie intéressée liée jugée non satisfaite", 0,
                    "Responsable de risque, Pilote du processus"),
            new Catalogue("N9", "Enjeu d'importance forte sans risque ni opportunité lié", 30,
                    "Responsable management des risques"),
            new Catalogue("N10", "Risque ou opportunité déclaré à la clôture d'une NC", 0,
                    "Responsable management des risques, Pilote du processus"),
            new Catalogue("N11", "Remontée non qualifiée dans le délai", 15, "Responsable management des risques"));

    record Catalogue(String code, String libelle, int delaiJours, String destinataires) {
    }

    private final RegleNotificationRepository depot;

    public RegleNotificationService(RegleNotificationRepository depot) {
        super(depot);
        this.depot = depot;
    }

    /** La liste de choix : le catalogue est livré à la première lecture de la direction. */
    @Override
    public List<RegleNotification> lister() {
        UUID directionId = com.qualiapproche.common.parametrage.DirectionCourante.exiger();
        List<RegleNotification> regles = super.lister();
        if (regles.isEmpty()) {
            LIVREES.forEach(c -> {
                RegleNotification regle = new RegleNotification();
                regle.setCode(c.code());
                regle.setLibelle(c.libelle());
                regle.setDelaiJours(c.delaiJours());
                regle.setDestinataires(c.destinataires());
                regle.setCanal("Courriel");
                regle.setActif(true);
                regle.setDirectionId(directionId);
                depot.save(regle);
            });
            regles = super.lister();
        }
        return regles;
    }

    @Override
    protected String nom() {
        return "règle de notification";
    }

    @Override
    protected RegleNotification nouveau() {
        return new RegleNotification();
    }

    @Override
    protected void recopier(RegleNotification saisie, RegleNotification cible) {
        cible.setCode(saisie.getCode() == null || saisie.getCode().isBlank() ? null : saisie.getCode().strip());
        cible.setLibelle(exigerTexte(saisie.getLibelle(), "événement"));
        cible.setDelaiJours(saisie.getDelaiJours());
        cible.setDestinataires(saisie.getDestinataires());
        cible.setCanal(saisie.getCanal());
        cible.setActif(saisie.isActif());
    }

    @Override
    protected void verifier(RegleNotification regle) {
        if (regle.getDelaiJours() < 0) {
            throw new com.qualiapproche.common.exception.BusinessException(
                    "Le délai d'une règle se compte en jours : il ne peut pas être négatif.",
                    org.springframework.http.HttpStatus.BAD_REQUEST);
        }
    }
}
