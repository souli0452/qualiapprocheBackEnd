package com.qualiapproche.contexte.service;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.messagerie.MessageSortant;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

/** Rappelle à son créateur, dans la cloche et sans courriel, le brouillon qu'il n'a pas soumis depuis trente jours (E0). */
@Component
public class BrouillonsOublies {

    private static final int JOURS = 30;
    /** Quelques jours de battement, pour qu'une ronde manquée se rattrape ; la clé fait qu'on ne sonne qu'une fois. */
    private static final int RATTRAPAGE = 7;

    private final EnjeuRepository depot;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final String lien;

    public BrouillonsOublies(EnjeuRepository depot, BoiteDEnvoi<MessageSortant> boiteDEnvoi,
                             @Value("${qualisira.enjeux.lien-enjeu:}") String lien) {
        this.depot = depot;
        this.boiteDEnvoi = boiteDEnvoi;
        this.lien = lien;
    }

    @Transactional
    public void rappeler(LocalDate jour) {
        LocalDate seuil = jour.minusDays(JOURS);
        depot.findAllByStatutAndArchiveFalseAndCreatedAtBetween(StatutEnjeu.BROUILLON, seuil.minusDays(RATTRAPAGE).atStartOfDay(),
                seuil.atTime(LocalTime.MAX)).stream().filter(e -> e.getCreatedById() != null).forEach(this::sonner);
    }

    private void sonner(Enjeu e) {
        boiteDEnvoi.deposer(AdressesMessagerie.DEPOTS_DE_NOTIFICATION, AdressesMessagerie.TYPE_DEPOT_DE_NOTIFICATION,
                DepotNotificationDto.builder().destinataireId(e.getCreatedById()).cleUnicite("ENJEU_BROUILLON:" + e.getId())
                        .code("ENJEU_BROUILLON").source("ENJEU").titre("Brouillon en attente – " + e.getReference())
                        .message("L'enjeu « " + e.getIntitule() + " » est au brouillon depuis " + JOURS + " jours : soumettez-le ou supprimez-le.")
                        .resourceId(e.getId().toString()).resourceType(CircuitDesEnjeux.FAMILLE)
                        .lien(lien.isBlank() ? null : lien.replace("{id}", e.getId().toString()))
                        .gravite(GraviteNotification.INFO).reveiller(false).build());
    }
}
