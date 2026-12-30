package com.qualiapproche.planification.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RemonteeDeclaree;
import com.qualiapproche.planification.entities.PropositionRemontee;
import com.qualiapproche.planification.numerotation.NumerotationDesRemontees;
import com.qualiapproche.planification.repository.PropositionRemonteeRepository;
import com.qualiapproche.planification.service.NotificationRemontee;
import com.qualiapproche.planification.service.ReglagesRemontees;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

@Slf4j
@Component
@RequiredArgsConstructor
public class RemonteesDeclarees {

    private final PropositionRemonteeRepository depot;
    private final NumerotationDesRemontees numerotation;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;
    private final ReglagesRemontees reglages;
    private final NotificationRemontee notifications;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.REMONTEES_DECLAREES)
    public void surMessage(Message message) {
        lecteur.lire(message, RemonteeDeclaree.class)
                .ifPresent(remontee -> recevoir(remontee, lecteur.identifiant(message)));
    }

    public PropositionRemontee recevoir(RemonteeDeclaree message, String identifiant) {
        if (!complet(message)) {
            log.error("Remontée {} écartée : déclaration, NC, direction, type, intitulé ou déclarant absent.", identifiant);
            return null;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return depot.findByDeclarationId(message.getDeclarationId()).orElse(null);
        }
        PropositionRemontee existante = depot.findByDeclarationId(message.getDeclarationId()).orElse(null);
        if (existante != null) {
            log.info("Déclaration {} déjà reçue sous {} : doublon écarté.", message.getDeclarationId(),
                    existante.getReference());
            return existante;
        }
        Instant reception = reglages.maintenant();
        PropositionRemontee proposition = PropositionRemontee.builder()
                .declarationId(message.getDeclarationId())
                .nonConformiteId(message.getNonConformiteId())
                .numeroNc(message.getNumeroNc().strip())
                .typeInitial(message.getType())
                .typeRetenu(message.getType())
                .intitule(message.getIntitule().strip())
                .evenementRedouteOuBenefice(texte(message.getEvenementRedouteOuBenefice()))
                .cause(texte(message.getCause()))
                .consequenceOuGain(texte(message.getConsequenceOuGain()))
                .niveauPressenti(message.getNiveauPressenti())
                .risqueExistantProcheId(message.getRisqueExistantProcheId())
                .risqueExistantProcheReference(texte(message.getRisqueExistantProcheReference()))
                .declareParId(message.getDeclareParId().strip())
                .declareParNom(texte(message.getDeclareParNom()))
                .declareeLe(message.getDeclareeLe())
                .recueLe(reception)
                .echeanceQualificationLe(reglages.echeance(message.getDirectionId(), reception))
                .build();
        proposition.setDirectionId(message.getDirectionId());
        proposition.setReference(numerotation.remontee(message.getDirectionId(),
                LocalDate.ofInstant(reception, ZoneOffset.UTC).getYear()));
        PropositionRemontee cree = depot.save(proposition);
        notifications.aQualifier(cree);
        return cree;
    }

    private static boolean complet(RemonteeDeclaree message) {
        return message != null && message.getDeclarationId() != null && message.getNonConformiteId() != null
                && message.getDirectionId() != null && message.getType() != null
                && message.getNumeroNc() != null && !message.getNumeroNc().isBlank()
                && message.getIntitule() != null && !message.getIntitule().isBlank()
                && message.getDeclareParId() != null && !message.getDeclareParId().isBlank();
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }
}
