package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.evaluation.client.PilotageClient;
import com.qualiapproche.evaluation.dto.ProcessusPiloteDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.RapportGlobal;
import com.qualiapproche.evaluation.entities.Signature;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import com.qualiapproche.evaluation.enumeration.StatutSignature;
import com.qualiapproche.evaluation.repository.RapportGlobalSpecification;
import com.qualiapproche.evaluation.repository.SignatureRepository;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Quels audits l'appelant peut lire (rapport d'observations, point 6).
 *
 * <p>Qui planifie, conduit ou valide les audits les voit tous dans sa direction, comme la portée
 * « toutes structures ». Qui n'a que la lecture — le pilote d'un processus — voit ceux des processus
 * qu'il pilote, ceux dont il est de l'équipe et ceux qu'il doit signer. Il lisait tous les audits
 * de sa direction.</p>
 *
 * <p>Le pilotage dit quels processus sont les siens. S'il ne répond pas, il n'en a aucun le temps de
 * la panne : mieux vaut une liste incomplète que les audits des autres.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VisibiliteDesAudits {

    private static final Duration RETENTION = Duration.ofMinutes(1);
    private static final Set<String> TITRES = Set.of("PILOTE", "COPILOTE");

    private final PermissionChecker permissions;
    private final PilotageClient pilotage;
    private final SignatureRepository signatures;

    private final Map<String, Entree> cache = new ConcurrentHashMap<>();

    private record Entree(Set<UUID> processus, Instant expiration) {
    }

    /** L'appelant ne voit-il qu'une partie des audits de sa direction ? */
    public boolean estRestreinte() {
        return !permissions.appelDeService()
                && !permissions.detient("audit-write", "audit-conduct", "audit-validate", PermissionsPortee.TOUTES_STRUCTURES);
    }

    public boolean voit(Audit audit) {
        return !estRestreinte() || estActeur(audit)
                || audit.getProcessusId() != null && mesProcessus().contains(audit.getProcessusId());
    }

    /**
     * L'appelant peut-il lire le rapport ? L'audité attend sa diffusion : avant, le rapport peut
     * encore changer (point 11). L'équipe, les signataires et les fonctions transverses, non.
     */
    public boolean voitLeRapport(Audit audit) {
        return !estRestreinte() || estActeur(audit) || estDiffuse(audit);
    }

    /** Diffusé par son circuit ; à l'ancienne, entièrement signé, ou l'audit clos. */
    private boolean estDiffuse(Audit audit) {
        if (audit.getRapportGlobal() != null) {
            return audit.getRapportGlobal().getStatut() == StatutRapportGlobal.DIFFUSE;
        }
        if (audit.getStatut() == StatutAudit.CLOTURE) {
            return true;
        }
        List<Signature> actives = signatures.findAllByAuditIdOrderByOrdreAsc(audit.getId()).stream()
                .filter(Signature::estActif).toList();
        return !actives.isEmpty() && actives.stream().allMatch(s -> s.getStatut() == StatutSignature.SIGNEE);
    }

    private boolean estActeur(Audit audit) {
        String moi = SecurityUtils.getCurrentUserId();
        return moi != null && (Stream.concat(Stream.ofNullable(audit.getResponsableEquipe()), audit.getMembresEquipe().stream())
                .map(Auditeur::getUtilisateurId).anyMatch(moi::equals)
                || signatures.findAllByAuditIdOrderByOrdreAsc(audit.getId()).stream()
                        .filter(Signature::estActif).anyMatch(s -> moi.equals(s.getSignataireId())));
    }

    /**
     * La même règle que {@link #voitLeRapport}, posée sur le registre des rapports : la page et
     * son total restent justes.
     */
    public Specification<RapportGlobal> restreindreLesRapports(Specification<RapportGlobal> criteres) {
        if (!estRestreinte()) {
            return criteres;
        }
        return criteres.and(RapportGlobalSpecification.avecAuditLisible(
                SecurityUtils.getCurrentUserId(), mesProcessus()));
    }

    /** La même règle que {@link #voit}, posée dans la requête : la page et son total restent justes. */
    public Specification<Audit> restreindre(Specification<Audit> criteres) {
        if (!estRestreinte()) {
            return criteres;
        }
        String moi = SecurityUtils.getCurrentUserId();
        Set<UUID> miens = mesProcessus();
        return criteres.and((racine, requete, cb) -> {
            List<Predicate> titres = new ArrayList<>();
            if (!miens.isEmpty()) {
                titres.add(racine.get("processusId").in(miens));
            }
            if (moi != null) {
                titres.add(cb.equal(racine.join("responsableEquipe", JoinType.LEFT).get("utilisateurId"), moi));
                Subquery<UUID> equipe = requete.subquery(UUID.class);
                Root<Audit> avecEquipe = equipe.from(Audit.class);
                equipe.select(avecEquipe.get("id"))
                        .where(cb.equal(avecEquipe.join("membresEquipe").get("utilisateurId"), moi));
                titres.add(racine.get("id").in(equipe));
                Subquery<UUID> aSigner = requete.subquery(UUID.class);
                Root<Signature> visa = aSigner.from(Signature.class);
                aSigner.select(visa.get("audit").get("id")).where(cb.equal(visa.get("signataireId"), moi),
                        cb.notEqual(visa.get("statut"), StatutSignature.REMPLACEE));
                titres.add(racine.get("id").in(aSigner));
            }
            return cb.or(titres.toArray(new Predicate[0]));
        });
    }

    private Set<UUID> mesProcessus() {
        String moi = SecurityUtils.getCurrentUserId();
        if (moi == null) {
            return Set.of();
        }
        Entree retenue = cache.get(moi);
        if (retenue != null && Instant.now().isBefore(retenue.expiration())) {
            return retenue.processus();
        }
        try {
            List<ProcessusPiloteDto> lus = pilotage.mesProcessus();
            Set<UUID> miens = lus == null ? Set.of() : lus.stream().filter(p -> TITRES.contains(p.getMonRole()))
                    .map(ProcessusPiloteDto::getId).filter(Objects::nonNull).collect(Collectors.toSet());
            cache.values().removeIf(e -> !Instant.now().isBefore(e.expiration()));
            cache.put(moi, new Entree(miens, Instant.now().plus(RETENTION)));
            return miens;
        } catch (Exception e) {
            log.warn("Processus de l'utilisateur {} illisibles auprès du pilotage, tenu pour n'en piloter aucun : {}",
                    moi, e.getMessage());
            return Set.of();
        }
    }
}
