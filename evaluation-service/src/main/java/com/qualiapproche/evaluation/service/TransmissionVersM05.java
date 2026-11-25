package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.dto.NonConformiteDAuditDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.EcartDAudit;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.evaluation.dto.TransmissionDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Constat;
import com.qualiapproche.evaluation.entities.NotationCritere;
import com.qualiapproche.evaluation.enumeration.ConstatRQAPBF;
import com.qualiapproche.evaluation.enumeration.NiveauNotationRQAPBF;
import com.qualiapproche.evaluation.enumeration.StatutConstat;
import com.qualiapproche.evaluation.messagerie.MessageSortant;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.NotationCritereRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * La transmission des écarts d'audit au module Non-conformités (M05).
 *
 * <p>« Le module Audit ne gère pas les plans d'actions » : un écart publié y part, et le
 * traitement — analyse des causes, plan d'actions, délais — se mène là-bas. Le dossier est
 * ouvert dans la structure auditée et soumis à son pilote, au nom de l'auditeur qui publie.</p>
 *
 * <p><b>Par le courtier.</b> Chaque écart part en message ({@link EcartDAudit}), déposé dans la
 * boîte d'envoi <i>dans la transaction qui le publie</i> : il n'existe que si la publication est
 * validée, et il est retenté jusqu'à être livré. Amelioration-service ouvre le dossier et répond
 * ({@link com.qualiapproche.common.messagerie.EcartDAuditTransmis}) ; la réponse est inscrite sur
 * l'écart par {@link #inscrire}. L'appel HTTP qu'il remplace traitait 25 écarts par passage sous
 * le jeton de l'auditeur : au-delà, ou une fois le jeton expiré, les écarts restaient sans dossier
 * (recette : 120 écarts RQAP-BF en attente).</p>
 *
 * <p>Un écart qui ne peut pas partir — l'audit ne désigne pas de processus audité — n'est pas
 * déposé : il reste à transmettre, la fiche le signale, et la reprise depuis l'audit le renverra
 * une fois corrigé. Renvoyer un écart déjà en route est sans effet : la clé d'origine rend le
 * dossier déjà ouvert, sans le doubler.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TransmissionVersM05 {

    private final ConstatRepository constats;
    private final NotationCritereRepository notations;
    private final RegleEcartRQAPBFService regles;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    /** Dans la transaction qui publie : le message n'existe que si la publication est validée. */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void aLaPublication(EcartsPublies ecarts) {
        TransmissionDto resultat = transmettre(ecarts);
        if (!resultat.getEchecs().isEmpty()) {
            log.warn("{} écart(s) d'audit ne partent pas au module Non-conformités : {}",
                    resultat.getEchecs().size(), resultat.getEchecs());
        }
    }

    /**
     * Renvoie ce qui, sur cet audit, est publié comme écart sans avoir encore de dossier — après
     * une panne, ou un audit sans processus désigné, corrigé depuis.
     */
    @Transactional
    public TransmissionDto reprendre(UUID auditId) {
        return transmettre(enAttente(auditId));
    }

    /**
     * Ce qui, sur cet audit, est publié comme écart sans avoir encore de dossier. À lire dans une
     * transaction : la reprise s'en sert, et la clôture, qui l'attend vide.
     */
    public EcartsPublies enAttente(UUID auditId) {
        List<UUID> constatIds = constats.findAllByAuditIdAndStatutOrderByDateSaisieAsc(auditId, StatutConstat.PUBLIE)
                .stream().filter(c -> c.estNonConformite() && c.getNonConformiteId() == null).map(Constat::getId).toList();
        List<NotationCritere> sansDossier = notations.publieesSansDossier(auditId);
        List<UUID> notationIds = List.of();
        if (!sansDossier.isEmpty()) {
            Set<NiveauNotationRQAPBF> enEcart = regles.niveauxEnEcart(sansDossier.get(0).getEvaluation().getDirectionId());
            notationIds = sansDossier.stream().filter(n -> n.constatRetenu(enEcart) == ConstatRQAPBF.NC)
                    .map(NotationCritere::getId).toList();
        }
        return new EcartsPublies(constatIds, notationIds);
    }

    /** Dépose un message par écart qui peut partir ; {@code restants} reste à zéro : rien n'attend de relance. */
    TransmissionDto transmettre(EcartsPublies ecarts) {
        TransmissionDto resultat = new TransmissionDto();
        ecarts.constatIds().forEach(id -> deposer(ecartDuConstat(id), resultat));
        ecarts.notationIds().forEach(id -> deposer(ecartDeLaNotation(id), resultat));
        return resultat;
    }

    private void deposer(Preparation preparation, TransmissionDto resultat) {
        if (preparation == null) {
            return;
        }
        if (preparation.raisonDeNePasPartir() != null) {
            resultat.getEchecs().add(preparation.libelle() + " : " + preparation.raisonDeNePasPartir());
            return;
        }
        boiteDEnvoi.deposer(AdressesMessagerie.ECARTS_D_AUDIT, AdressesMessagerie.TYPE_ECART_D_AUDIT, preparation.message());
        resultat.setTransmis(resultat.getTransmis() + 1);
    }

    /**
     * Inscrit sur l'écart le dossier qu'amelioration-service a ouvert pour lui. Sans effet si la
     * clé ne désigne plus rien, ou si le même dossier y est déjà : une réponse peut arriver deux fois.
     */
    @Transactional
    public void inscrire(String cleOrigine, UUID nonConformiteId, String numero) {
        if (cleOrigine == null || nonConformiteId == null) {
            return;
        }
        UUID id = idDeLaCle(cleOrigine, CLE_CONSTAT);
        if (id != null) {
            constats.findById(id).ifPresent(c -> {
                c.setNonConformiteId(nonConformiteId);
                c.setNumeroNonConformite(numero);
                constats.save(c);
            });
            return;
        }
        id = idDeLaCle(cleOrigine, CLE_NOTATION);
        if (id != null) {
            notations.findById(id).ifPresent(n -> {
                n.setNonConformiteId(nonConformiteId);
                n.setNumeroNonConformite(numero);
                notations.save(n);
            });
            return;
        }
        log.warn("Réponse du module Non-conformités ignorée : clé d'origine inconnue « {} ».", cleOrigine);
    }

    static final String CLE_CONSTAT = "AUDIT-CONSTAT:";
    static final String CLE_NOTATION = "AUDIT-RQAPBF:";

    private static UUID idDeLaCle(String cle, String prefixe) {
        if (!cle.startsWith(prefixe)) {
            return null;
        }
        try {
            return UUID.fromString(cle.substring(prefixe.length()).strip());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Ce qui part pour un écart, ou la raison pour laquelle il ne peut pas partir. */
    record Preparation(String libelle, EcartDAudit message, String raisonDeNePasPartir) {
    }

    private Preparation ecartDuConstat(UUID id) {
        Constat c = constats.findById(id).orElse(null);
        if (c == null || c.getNonConformiteId() != null || c.getStatut() != StatutConstat.PUBLIE || !c.estNonConformite()) {
            return null;
        }
        Audit audit = c.getAudit();
        String origine = c.getPointControle() != null ? c.getPointControle().getLibelle()
                : c.getCritereAudit() != null ? c.getCritereAudit() : "constat";
        String libelle = "Constat « " + court(origine) + " » de " + audit.getReference();
        StringBuilder justification = new StringBuilder()
                .append("Constat d'audit ").append(audit.getReference()).append(" — ")
                .append(c.getNature().getLibelle()).append(".\n");
        ligne(justification, "Point de contrôle", c.getPointControle() == null ? null : c.getPointControle().getLibelle());
        ligne(justification, "Critère", c.getCritereAudit());
        ligne(justification, "Observation", c.getObservation());
        ligne(justification, "Commentaire de l'équipe", c.getCommentaireEquipe());
        return preparation(libelle, audit, CLE_CONSTAT + id, justification.toString(),
                "Audit " + audit.getReference() + " — " + court(origine), c.getNature().getNiveauNonConformiteId(),
                auteurDe(c.getUpdateById(), c.getCreatedById()));
    }

    private Preparation ecartDeLaNotation(UUID id) {
        NotationCritere n = notations.findById(id).orElse(null);
        if (n == null || n.getNonConformiteId() != null || !n.estPublie()
                || n.constatRetenu(regles.niveauxEnEcart(n.getEvaluation().getDirectionId())) != ConstatRQAPBF.NC) {
            return null;
        }
        Audit audit = n.getEvaluation().getAudit();
        String libelle = "Critère RQAP-BF " + n.getNoeud().getCode() + " de " + audit.getReference();
        StringBuilder justification = new StringBuilder()
                .append("Évaluation RQAP-BF de l'audit ").append(audit.getReference()).append(" — critère ")
                .append(n.getNoeud().getCode()).append(" : ").append(n.getNoeud().getLibelle()).append('\n');
        ligne(justification, "Niveau de conformité", n.getNiveau().getLibelle());
        ligne(justification, "Éléments de preuve", n.getPreuve());
        ligne(justification, "Commentaire", n.getCommentaire());
        return preparation(libelle, audit, CLE_NOTATION + id, justification.toString(),
                "Audit " + audit.getReference() + " — RQAP-BF " + n.getNoeud().getCode(), null,
                auteurDe(n.getUpdateById(), n.getCreatedById()));
    }

    /**
     * L'auteur du dossier : la personne qui publie ou relance, celle de la requête en cours. Sans
     * requête, celle qui a touché l'écart en dernier — sa publication le verrouille.
     */
    private static Auteur auteurDe(String modifiePar, String creePar) {
        String moi = SecurityUtils.getCurrentUserId();
        if (moi != null) {
            return new Auteur(moi, SecurityUtils.getCurrentUserFullName());
        }
        return new Auteur(modifiePar != null ? modifiePar : creePar, null);
    }

    private record Auteur(String id, String nom) {
    }

    private static Preparation preparation(String libelle, Audit audit, String cle, String justification,
                                           String origine, UUID niveau, Auteur auteur) {
        if (audit.getProcessusId() == null) {
            return new Preparation(libelle, null, "l'audit ne désigne pas de processus audité, à qui"
                    + " adresser la non-conformité");
        }
        if (auteur.id() == null) {
            return new Preparation(libelle, null, "personne n'est désigné pour en être l'auteur");
        }
        return new Preparation(libelle, EcartDAudit.builder()
                .ecart(NonConformiteDAuditDto.builder()
                        .cleOrigine(cle)
                        .structureConcerneeId(audit.getProcessusId().toString())
                        .justification(justification)
                        .origineLibelle(origine)
                        .typeNonConformiteId(audit.getType() == null ? null : audit.getType().getTypeNonConformiteId())
                        .niveauNonConformiteId(niveau)
                        .soumettre(true)
                        .build())
                .auteurId(auteur.id())
                .auteurNom(auteur.nom())
                .directionId(audit.getDirectionId())
                .build(), null);
    }

    private static void ligne(StringBuilder texte, String titre, String valeur) {
        if (valeur != null && !valeur.isBlank()) {
            texte.append(titre).append(" : ").append(valeur.strip()).append('\n');
        }
    }

    private static String court(String texte) {
        String net = texte.strip();
        return net.length() > 80 ? net.substring(0, 80) + "…" : net;
    }
}
