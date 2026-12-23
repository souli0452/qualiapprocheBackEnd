package com.qualiapproche.amelioration.service;

import com.qualiapproche.amelioration.entities.DeclarationRemontee;
import com.qualiapproche.amelioration.entities.NonConformite;
import com.qualiapproche.amelioration.messagerie.MessagesAuMoteur;
import com.qualiapproche.amelioration.messagerie.RemonteesDeclarees;
import com.qualiapproche.amelioration.repository.DeclarationRemonteeRepository;
import com.qualiapproche.amelioration.repository.NonConformiteRepository;
import com.qualiapproche.common.dto.DeclarationRemonteeDto;
import com.qualiapproche.common.dto.RemonteesDeClotureDto;
import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.enumeration.Etat;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.RemonteeDeclaree;
import com.qualiapproche.common.messagerie.RemonteeTraitee;
import com.qualiapproche.common.utils.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeclarationRemonteeService {
    private final DeclarationRemonteeRepository repository;
    private final NonConformiteRepository nonConformiteRepository;
    private final RemonteesDeclarees publications;
    private final ParametreRemontee parametre;
    private final MessagesAuMoteur moteur;

    @Transactional(readOnly = true)
    public RemonteesDeClotureDto lire(UUID nonConformiteId) {
        return RemonteesDeClotureDto.builder()
                .declarations(repository.findByNonConformiteIdOrderByCreatedAtAsc(nonConformiteId).stream()
                        .map(this::versDto).toList())
                .aucunRisqueIdentifie(nonConformiteRepository.findById(nonConformiteId)
                        .map(NonConformite::getAucunRisqueIdentifie).orElse(null))
                .declarationObligatoire(parametre.declarationObligatoire())
                .build();
    }

    /** Enregistre le formulaire sans publier : seule la clôture franchie déclenche l'envoi. */
    @Transactional
    public RemonteesDeClotureDto enregistrer(UUID nonConformiteId, RemonteesDeClotureDto saisie) {
        NonConformite nc = nonConformite(nonConformiteId);
        List<DeclarationRemontee> existantes = repository.findByNonConformiteIdOrderByCreatedAtAsc(nonConformiteId);
        if (nc.getEtatTraitement() == Etat.CLOTURE
                || existantes.stream().anyMatch(d -> d.getStatut() != StatutRemontee.BROUILLON)) {
            throw new BusinessException("Les déclarations déjà publiées à la clôture ne se modifient plus.",
                    HttpStatus.CONFLICT);
        }

        List<DeclarationRemonteeDto> declarations = saisie.getDeclarations() == null
                ? List.of() : saisie.getDeclarations();
        if (!declarations.isEmpty() && Boolean.TRUE.equals(saisie.getAucunRisqueIdentifie())) {
            throw new BusinessException("Déclarer un risque ou une opportunité et cocher « aucun risque identifié » "
                    + "sont deux réponses incompatibles.", HttpStatus.BAD_REQUEST);
        }

        Map<UUID, DeclarationRemontee> parId = new HashMap<>();
        existantes.forEach(d -> parId.put(d.getId(), d));
        List<DeclarationRemontee> conservees = new ArrayList<>();
        for (DeclarationRemonteeDto ligne : declarations) {
            DeclarationRemontee cible = ligne.getId() == null ? new DeclarationRemontee() : parId.remove(ligne.getId());
            if (cible == null) {
                throw new BusinessException("Une déclaration du formulaire n'appartient pas à cette non-conformité.",
                        HttpStatus.BAD_REQUEST);
            }
            recopier(ligne, cible, nonConformiteId);
            conservees.add(cible);
        }
        repository.deleteAll(parId.values());
        repository.saveAll(conservees);
        nc.setAucunRisqueIdentifie(declarations.isEmpty() ? saisie.getAucunRisqueIdentifie() : false);
        nonConformiteRepository.save(nc);
        return lire(nonConformiteId);
    }

    /**
     * Valide la collecte et publie chaque nouvelle déclaration. Appelé par le retour du circuit,
     * dans la transaction qui inscrit la clôture : la base est à jour avant le dépôt dans l'outbox.
     */
    @Transactional
    public void publierALaCloture(NonConformite nc) {
        List<DeclarationRemontee> declarations = repository.findByNonConformiteIdOrderByCreatedAtAsc(nc.getId());
        boolean aucun = Boolean.TRUE.equals(nc.getAucunRisqueIdentifie());
        if (declarations.isEmpty()) {
            if (parametre.declarationObligatoire() && !aucun) {
                throw new BusinessException("À la clôture, déclarez au moins un risque ou une opportunité, "
                        + "ou cochez explicitement « aucun risque identifié ».", HttpStatus.CONFLICT);
            }
            return;
        }
        if (aucun) {
            throw new BusinessException("La réponse « aucun risque identifié » contredit les déclarations enregistrées.",
                    HttpStatus.CONFLICT);
        }

        Instant maintenant = Instant.now();
        List<DeclarationRemontee> aPublier = declarations.stream()
                .filter(d -> d.getStatut() == StatutRemontee.BROUILLON)
                .toList();
        for (DeclarationRemontee declaration : aPublier) {
            valider(declaration);
            declaration.setStatut(StatutRemontee.A_QUALIFIER);
            declaration.setDeclareParId(SecurityUtils.getAuteurId());
            declaration.setDeclareParNom(SecurityUtils.getAuteurNom());
            declaration.setDeclareeLe(LocalDateTime.ofInstant(maintenant, ZoneId.systemDefault()));
            if (declaration.getDirectionId() == null) {
                declaration.setDirectionId(nc.getDirectionId());
            }
        }
        repository.saveAllAndFlush(aPublier);
        aPublier.forEach(declaration -> publications.publier(versMessage(declaration, nc, maintenant)));
    }

    @Transactional
    public void appliquerRetour(RemonteeTraitee retour) {
        DeclarationRemontee declaration = repository.findById(retour.getDeclarationId())
                .orElseThrow(() -> new BusinessException("La déclaration qualifiée est introuvable.", HttpStatus.NOT_FOUND));
        if (!declaration.getNonConformiteId().equals(retour.getNonConformiteId())) {
            throw new BusinessException("La déclaration et la non-conformité du retour ne correspondent pas.",
                    HttpStatus.BAD_REQUEST);
        }
        validerRetour(retour);
        declaration.setDecisionRetour(retour.getDecision());
        declaration.setStatut(StatutRemontee.valueOf(retour.getDecision().name()));
        declaration.setElementId(retour.getElementId());
        declaration.setReferenceRetour(texteLibre(retour.getReference()));
        declaration.setTypeRetenu(retour.getTypeRetenu());
        declaration.setMotifRetour(texteLibre(retour.getMotif()));
        Instant date = retour.getTraiteeLe() == null ? Instant.now() : retour.getTraiteeLe();
        declaration.setTraiteeLe(LocalDateTime.ofInstant(date, ZoneId.systemDefault()));
        repository.save(declaration);
        annoncerLeRetour(declaration);
    }

    /** Le courriel M10 : la suite donnée, à celui qui a déclaré la proposition, copie au pilote de la NC. */
    private void annoncerLeRetour(DeclarationRemontee declaration) {
        NonConformite nc = nonConformiteRepository.findById(declaration.getNonConformiteId()).orElse(null);
        if (nc == null || declaration.getDeclareParId() == null) {
            return;
        }
        Map<String, String> valeurs = new HashMap<>();
        valeurs.put("declarantId", declaration.getDeclareParId());
        valeurs.put("referenceNc", nc.getNumeroReference());
        valeurs.put("intitule", declaration.getIntitule());
        valeurs.put("reference", declaration.getReferenceRetour());
        valeurs.put("observation", declaration.getMotifRetour());
        valeurs.put("suite", switch (declaration.getDecisionRetour()) {
            case INTEGRE -> "intégrée au registre";
            case RATTACHE -> "rattachée à un risque existant";
            case REQUALIFIEE -> declaration.getTypeRetenu() == TypeRemontee.OPPORTUNITE
                    ? "requalifiée en opportunité" : "requalifiée en risque";
            case REJETE -> "non retenue";
            default -> "en cours de qualification";
        });
        String structure = nc.getStructureSoumissionId();
        moteur.demanderCourriel(DemandeDeCourriel.builder().modele("remonteeTraitee").typeRessource("NON_CONFORMITE")
                .ressourceId(nc.getId()).destinataires("@DECLARANT")
                // Sans structure connue, la copie partirait aux pilotes de toutes les structures.
                .copies(structure == null || structure.isBlank() ? null : "PILOTE").structureId(structure)
                .valeurs(valeurs).build());
    }

    private NonConformite nonConformite(UUID id) {
        return nonConformiteRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Cette non-conformité n'existe pas.", HttpStatus.NOT_FOUND));
    }

    private static void recopier(DeclarationRemonteeDto source, DeclarationRemontee cible, UUID nonConformiteId) {
        cible.setNonConformiteId(nonConformiteId);
        cible.setType(source.getType());
        cible.setIntitule(texteLibre(source.getIntitule()));
        cible.setEvenementRedouteOuBenefice(texteLibre(source.getEvenementRedouteOuBenefice()));
        cible.setCause(texteLibre(source.getCause()));
        cible.setConsequenceOuGain(texteLibre(source.getConsequenceOuGain()));
        cible.setNiveauPressenti(source.getNiveauPressenti());
        cible.setRisqueExistantProcheId(source.getRisqueExistantProcheId());
        cible.setRisqueExistantProcheReference(texteLibre(source.getRisqueExistantProcheReference()));
        cible.setStatut(StatutRemontee.BROUILLON);
        cible.setDecisionRetour(null);
        cible.setElementId(null);
        cible.setReferenceRetour(null);
        cible.setTypeRetenu(null);
        cible.setMotifRetour(null);
        cible.setDeclareeLe(null);
        cible.setTraiteeLe(null);
    }

    private static void valider(DeclarationRemontee declaration) {
        if (declaration.getType() == null || declaration.getNiveauPressenti() == null
                || declaration.getIntitule() == null || declaration.getEvenementRedouteOuBenefice() == null
                || declaration.getCause() == null || declaration.getConsequenceOuGain() == null) {
            throw new BusinessException("Chaque déclaration doit porter son type, son intitulé, l'événement redouté "
                    + "ou le bénéfice, la cause, la conséquence ou le gain, et le niveau pressenti.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static void validerRetour(RemonteeTraitee retour) {
        DecisionRemontee decision = retour.getDecision();
        if (decision == DecisionRemontee.REJETE || decision == DecisionRemontee.REQUALIFIEE) {
            if (retour.getMotif() == null || retour.getMotif().isBlank()) {
                throw new BusinessException("Le motif est obligatoire pour un rejet ou une requalification.",
                        HttpStatus.BAD_REQUEST);
            }
        }
        if (decision == DecisionRemontee.REQUALIFIEE && retour.getTypeRetenu() == null) {
            throw new BusinessException("Une requalification doit indiquer le type retenu.", HttpStatus.BAD_REQUEST);
        }
        if (decision == DecisionRemontee.INTEGRE || decision == DecisionRemontee.RATTACHE
                || decision == DecisionRemontee.REQUALIFIEE) {
            if (retour.getElementId() == null || retour.getReference() == null || retour.getReference().isBlank()) {
                throw new BusinessException("La référence et l'identifiant du risque ou de l'opportunité sont obligatoires.",
                        HttpStatus.BAD_REQUEST);
            }
        }
    }

    private static RemonteeDeclaree versMessage(DeclarationRemontee declaration, NonConformite nc, Instant date) {
        return RemonteeDeclaree.builder()
                .declarationId(declaration.getId())
                .nonConformiteId(nc.getId())
                .numeroNc(nc.getNumeroReference())
                .directionId(declaration.getDirectionId())
                .type(declaration.getType())
                .intitule(declaration.getIntitule())
                .evenementRedouteOuBenefice(declaration.getEvenementRedouteOuBenefice())
                .cause(declaration.getCause())
                .consequenceOuGain(declaration.getConsequenceOuGain())
                .niveauPressenti(declaration.getNiveauPressenti())
                .risqueExistantProcheId(declaration.getRisqueExistantProcheId())
                .risqueExistantProcheReference(declaration.getRisqueExistantProcheReference())
                .declareParId(declaration.getDeclareParId())
                .declareParNom(declaration.getDeclareParNom())
                .declareeLe(date)
                .build();
    }

    private DeclarationRemonteeDto versDto(DeclarationRemontee declaration) {
        return DeclarationRemonteeDto.builder()
                .id(declaration.getId())
                .nonConformiteId(declaration.getNonConformiteId())
                .type(declaration.getType())
                .intitule(declaration.getIntitule())
                .evenementRedouteOuBenefice(declaration.getEvenementRedouteOuBenefice())
                .cause(declaration.getCause())
                .consequenceOuGain(declaration.getConsequenceOuGain())
                .niveauPressenti(declaration.getNiveauPressenti())
                .risqueExistantProcheId(declaration.getRisqueExistantProcheId())
                .risqueExistantProcheReference(declaration.getRisqueExistantProcheReference())
                .statut(declaration.getStatut())
                .decisionRetour(declaration.getDecisionRetour())
                .elementId(declaration.getElementId())
                .referenceRetour(declaration.getReferenceRetour())
                .typeRetenu(declaration.getTypeRetenu())
                .motifRetour(declaration.getMotifRetour())
                .declareeLe(declaration.getDeclareeLe())
                .traiteeLe(declaration.getTraiteeLe())
                .build();
    }

    private static String texteLibre(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }
}
