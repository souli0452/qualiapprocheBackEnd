package com.qualiapproche.planification.pilotage.habilitation;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.pilotage.processus.AnnuaireClient;
import com.qualiapproche.planification.pilotage.processus.RoleSurLeProcessus;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Le seul endroit qui dit qui pilote quoi (UC-20) : tout le module lui pose la question, par
 * {@link com.qualiapproche.planification.pilotage.processus.ProcessusService}.
 *
 * <p><b>La règle.</b> Les habilitations en cours décident. Un processus qui a une équipe nommée
 * n'écoute qu'elle : un porteur du rôle PILOTE dans sa structure n'y est plus rien s'il n'y est
 * pas nommé.</p>
 *
 * <p><b>La transition.</b> Avant qu'un processus ait son équipe, et tant que le repli est ouvert
 * ({@code PILOTAGE_REPLI_SUR_ROLES}, ouvert par défaut), l'ancienne règle vaut pour lui : les
 * porteurs des rôles PILOTE et COPILOTE dans sa structure. Le déploiement ne retire ainsi l'accès
 * à personne ; le repli se ferme une fois les équipes saisies. Le repli se juge processus par
 * processus, et non personne par personne : un processus n'a jamais deux pilotes, l'un nommé,
 * l'autre par son rôle.</p>
 */
@Slf4j
@Component
public class Habilitations {

    static final String ROLE_PILOTE = "PILOTE";
    static final String ROLE_COPILOTE = "COPILOTE";

    private final HabilitationProcessusRepository depot;
    private final PermissionChecker perm;
    private final AnnuaireClient annuaire;
    private final boolean repliSurRoles;

    public Habilitations(HabilitationProcessusRepository depot, PermissionChecker perm, AnnuaireClient annuaire,
                         @Value("${qualisira.pilotage.habilitations.repli-sur-roles:true}") boolean repliSurRoles) {
        this.depot = depot;
        this.perm = perm;
        this.annuaire = annuaire;
        this.repliSurRoles = repliSurRoles;
        if (repliSurRoles) {
            log.info("Pilotage : repli sur les rôles PILOTE / COPILOTE ouvert pour les processus sans équipe nommée.");
        }
    }

    /** Le rôle de l'appelant sur un processus : PILOTE, COPILOTE, ou rien. La consultation globale n'en est pas un. */
    public Optional<RoleSurLeProcessus> monRoleSur(UUID processusId) {
        if (processusId == null) {
            return Optional.empty();
        }
        String moi = SecurityUtils.getCurrentUserId();
        if (moi != null) {
            Optional<HabilitationProcessus> nomme = depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(processusId, moi);
            if (nomme.isPresent()) {
                return Optional.of(nomme.get().getRole());
            }
        }
        return enRepli(processusId) ? roleParLeJeton(processusId) : Optional.empty();
    }

    /** Les processus de l'appelant et son rôle sur chacun, nommé ou, en transition, par son rôle. */
    public Map<UUID, RoleSurLeProcessus> mesProcessus(UUID directionId) {
        Map<UUID, RoleSurLeProcessus> miens = new LinkedHashMap<>();
        String moi = SecurityUtils.getCurrentUserId();
        if (moi != null) {
            depot.findAllByDirectionIdAndUtilisateurIdAndDateFinIsNull(directionId, moi)
                    .forEach(h -> miens.put(h.getStructureId(), h.getRole()));
        }
        UUID maStructure = maStructure();
        if (maStructure != null && !miens.containsKey(maStructure) && enRepli(maStructure)) {
            roleParLeJeton(maStructure).ifPresent(role -> miens.put(maStructure, role));
        }
        return miens;
    }

    /** Le pilote en cours d'un processus, s'il est nommé. */
    public Optional<HabilitationProcessus> piloteNomme(UUID processusId) {
        return depot.findByStructureIdAndRoleAndDateFinIsNull(processusId, RoleSurLeProcessus.PILOTE);
    }

    /**
     * Qui décide des résultats soumis sur ce processus : l'identifiant de son pilote nommé, que le
     * circuit tiendra pour titulaire du dossier.
     *
     * <p>Le module décide qui pilote ; le circuit vérifie seulement que celui qui décide est bien
     * celui que le module a désigné. En transition, un processus sans équipe n'a pas de titulaire :
     * le circuit s'en tient à son habilitation par rôle. Sans pilote nommé et hors transition,
     * personne ne pourrait décider : la soumission est refusée plutôt que d'immobiliser le dossier.</p>
     */
    public Optional<String> titulaireDesDecisions(UUID processusId) {
        Optional<HabilitationProcessus> pilote = piloteNomme(processusId);
        if (pilote.isPresent()) {
            return Optional.of(pilote.get().getUtilisateurId());
        }
        if (enRepli(processusId)) {
            return Optional.empty();
        }
        throw new BusinessException("Le processus n'a pas de pilote nommé : personne ne pourrait valider ce résultat. "
                + "Voyez avec le responsable qualité.", HttpStatus.CONFLICT);
    }

    /**
     * Le pilote et les copilotes d'un processus : son équipe nommée ou, en transition, les porteurs
     * des rôles dans sa structure. Sans jeton : la ronde des alertes y fait appel. L'annuaire
     * injoignable laisse remonter son erreur — à l'appelant de dire si elle bloque.
     */
    public Equipe equipe(UUID processusId) {
        List<HabilitationProcessus> nommes = depot.findAllByStructureIdAndDateFinIsNullOrderByRoleAscUtilisateurNomAsc(processusId);
        if (!nommes.isEmpty() || !repliSurRoles) {
            return new Equipe(destinataires(nommes, RoleSurLeProcessus.PILOTE), destinataires(nommes, RoleSurLeProcessus.COPILOTE));
        }
        return new Equipe(porteurs(ROLE_PILOTE, processusId), porteurs(ROLE_COPILOTE, processusId));
    }

    /** Pilotes et copilotes d'un processus, à qui écrire. */
    public record Equipe(List<DestinataireDto> pilotes, List<DestinataireDto> copilotes) {

        /** Chacun une fois, le pilote d'abord. */
        public List<DestinataireDto> tous() {
            Map<String, DestinataireDto> parPersonne = new LinkedHashMap<>();
            for (DestinataireDto d : concatener(pilotes, copilotes)) {
                parPersonne.putIfAbsent(d.getUserId() != null ? d.getUserId() : d.getEmail(), d);
            }
            return new ArrayList<>(parPersonne.values());
        }

        private static List<DestinataireDto> concatener(List<DestinataireDto> a, List<DestinataireDto> b) {
            List<DestinataireDto> tous = new ArrayList<>(a);
            tous.addAll(b);
            return tous;
        }
    }

    boolean repliOuvert() {
        return repliSurRoles;
    }

    private boolean enRepli(UUID processusId) {
        return repliSurRoles && !depot.existsByStructureIdAndDateFinIsNull(processusId);
    }

    /** L'ancienne règle : le rôle porté, dans la structure de rattachement. */
    private Optional<RoleSurLeProcessus> roleParLeJeton(UUID processusId) {
        if (!Objects.equals(processusId, maStructure())) {
            return Optional.empty();
        }
        if (perm.detient(ROLE_PILOTE)) {
            return Optional.of(RoleSurLeProcessus.PILOTE);
        }
        return perm.detient(ROLE_COPILOTE) ? Optional.of(RoleSurLeProcessus.COPILOTE) : Optional.empty();
    }

    private static UUID maStructure() {
        String structureId = SecurityUtils.getCurrentUserStructureId();
        try {
            return structureId == null ? null : UUID.fromString(structureId);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static List<DestinataireDto> destinataires(List<HabilitationProcessus> nommes, RoleSurLeProcessus role) {
        return nommes.stream().filter(h -> h.getRole() == role)
                .map(h -> DestinataireDto.builder().userId(h.getUtilisateurId()).email(h.getUtilisateurEmail())
                        .nomComplet(h.getUtilisateurNom()).build())
                .toList();
    }

    private List<DestinataireDto> porteurs(String role, UUID processusId) {
        List<DestinataireDto> porteurs = annuaire.porteursDuRole(role, processusId.toString());
        return porteurs == null ? List.of() : porteurs;
    }

    /**
     * L'équipe pour l'affichage : l'annuaire injoignable ne bloque pas, rôle par rôle — un pilote
     * lisible reste affiché si les copilotes ne le sont pas.
     */
    public Equipe equipeOuVide(UUID processusId) {
        List<HabilitationProcessus> nommes = depot.findAllByStructureIdAndDateFinIsNullOrderByRoleAscUtilisateurNomAsc(processusId);
        if (!nommes.isEmpty() || !repliSurRoles) {
            return new Equipe(destinataires(nommes, RoleSurLeProcessus.PILOTE), destinataires(nommes, RoleSurLeProcessus.COPILOTE));
        }
        return new Equipe(porteursOuRien(ROLE_PILOTE, processusId), porteursOuRien(ROLE_COPILOTE, processusId));
    }

    private List<DestinataireDto> porteursOuRien(String role, UUID processusId) {
        try {
            return porteurs(role, processusId);
        } catch (FeignException e) {
            log.warn("Porteurs du rôle {} dans {} illisibles : {}", role, processusId, e.getMessage());
            return List.of();
        }
    }
}
