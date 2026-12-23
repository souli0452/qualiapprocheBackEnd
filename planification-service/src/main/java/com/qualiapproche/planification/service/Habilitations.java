package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.client.AnnuaireClient;
import com.qualiapproche.planification.entities.HabilitationProcessus;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import com.qualiapproche.planification.repository.HabilitationProcessusRepository;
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
 * {@link com.qualiapproche.planification.service.ProcessusService}.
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

    /**
     * Le rôle d'une personne donnée sur un processus — pas forcément l'appelant : l'auteur d'une
     * décision reçue du circuit, le demandeur d'une rectification, une autorité de validation.
     *
     * <p>Même règle que {@link #monRoleSur} : l'équipe nommée d'abord ; en transition, le rôle porté
     * dans la structure, que l'annuaire dit pour un autre que l'appelant. L'annuaire injoignable
     * laisse remonter son erreur : à l'appelant de dire si elle bloque.</p>
     */
    public Optional<RoleSurLeProcessus> roleDe(UUID processusId, String utilisateurId) {
        if (processusId == null || utilisateurId == null || utilisateurId.isBlank()) {
            return Optional.empty();
        }
        if (utilisateurId.equals(SecurityUtils.getCurrentUserId())) {
            return monRoleSur(processusId);
        }
        Optional<HabilitationProcessus> nomme = depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(processusId, utilisateurId);
        if (nomme.isPresent()) {
            return Optional.of(nomme.get().getRole());
        }
        if (!enRepli(processusId)) {
            return Optional.empty();
        }
        if (porteurs(ROLE_PILOTE, processusId).stream().anyMatch(d -> utilisateurId.equals(d.getUserId()))) {
            return Optional.of(RoleSurLeProcessus.PILOTE);
        }
        return porteurs(ROLE_COPILOTE, processusId).stream().anyMatch(d -> utilisateurId.equals(d.getUserId()))
                ? Optional.of(RoleSurLeProcessus.COPILOTE) : Optional.empty();
    }

    /** Cette personne est-elle le pilote du processus ? Voir {@link #roleDe}. */
    public boolean estPilote(UUID processusId, String utilisateurId) {
        return roleDe(processusId, utilisateurId).filter(RoleSurLeProcessus.PILOTE::equals).isPresent();
    }

    /** Le pilote en cours d'un processus, s'il est nommé. */
    public Optional<HabilitationProcessus> piloteNomme(UUID processusId) {
        return depot.findByStructureIdAndRoleAndDateFinIsNull(processusId, RoleSurLeProcessus.PILOTE);
    }

    /**
     * Qui décide des résultats soumis sur ce processus : l'identifiant de la personne que le circuit
     * tiendra pour titulaire du dossier. Il y en a toujours un : les étapes du circuit des résultats
     * n'admettent que leur titulaire ({@code @TITULAIRE}), et un dossier ouvert sans titulaire ne
     * pourrait plus être décidé par personne.
     *
     * <ul>
     *   <li>le pilote nommé, s'il y en a un ;</li>
     *   <li>en transition (processus sans équipe nommée), le porteur du rôle PILOTE dans la structure
     *       du processus — s'il est seul. Aucun porteur, ou plusieurs : le module ne choisit pas au
     *       hasard qui décidera, la soumission est refusée et invite à nommer le pilote ;</li>
     *   <li>hors transition, sans pilote nommé : personne ne pourrait décider, la soumission est
     *       refusée plutôt que d'immobiliser le dossier.</li>
     * </ul>
     *
     * <p>L'annuaire injoignable laisse remonter son erreur : à l'appelant de la traduire.</p>
     */
    public String titulaireDesDecisions(UUID processusId) {
        Optional<HabilitationProcessus> pilote = piloteNomme(processusId);
        if (pilote.isPresent()) {
            return pilote.get().getUtilisateurId();
        }
        if (!enRepli(processusId)) {
            throw new BusinessException("Le processus n'a pas de pilote nommé : personne ne pourrait valider ce résultat. "
                    + "Voyez avec le responsable qualité.", HttpStatus.CONFLICT);
        }
        List<DestinataireDto> porteurs = porteursDistincts(processusId);
        if (porteurs.size() == 1) {
            return porteurs.get(0).getUserId();
        }
        if (porteurs.isEmpty()) {
            throw new BusinessException("Le processus n'a ni pilote nommé ni porteur du rôle PILOTE dans sa structure : personne"
                    + " ne pourrait valider ce résultat. Le responsable qualité doit nommer son pilote.", HttpStatus.CONFLICT);
        }
        throw new BusinessException("Le processus n'a pas de pilote nommé, et " + porteurs.size() + " personnes portent le rôle"
                + " PILOTE dans sa structure : le module ne choisit pas qui décidera. Le responsable qualité doit nommer"
                + " son pilote.", HttpStatus.CONFLICT);
    }

    /**
     * Le titulaire des décisions s'il se détermine, sans refus : la même règle que
     * {@link #titulaireDesDecisions}, vide là où elle refuserait. Pour reconnaître le titulaire
     * après coup — une décision reçue du circuit, un report de titulaire.
     */
    public Optional<String> titulaireConnu(UUID processusId) {
        Optional<HabilitationProcessus> pilote = piloteNomme(processusId);
        if (pilote.isPresent()) {
            return Optional.of(pilote.get().getUtilisateurId());
        }
        if (!enRepli(processusId)) {
            return Optional.empty();
        }
        List<DestinataireDto> porteurs = porteursDistincts(processusId);
        return porteurs.size() == 1 ? Optional.of(porteurs.get(0).getUserId()) : Optional.empty();
    }

    /** Les porteurs du rôle PILOTE dans la structure, chacun une fois, identifiés. */
    private List<DestinataireDto> porteursDistincts(UUID processusId) {
        Map<String, DestinataireDto> parPersonne = new LinkedHashMap<>();
        porteurs(ROLE_PILOTE, processusId).stream()
                .filter(d -> d.getUserId() != null && !d.getUserId().isBlank())
                .forEach(d -> parPersonne.putIfAbsent(d.getUserId(), d));
        return new ArrayList<>(parPersonne.values());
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
