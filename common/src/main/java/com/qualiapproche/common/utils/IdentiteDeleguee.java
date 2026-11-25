package com.qualiapproche.common.utils;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Un geste qu'un <b>service</b> accomplit au nom d'une personne, hors de toute requête de celle-ci.
 *
 * <p>Seul cas d'usage : les écarts d'audit. Un écart publié ouvre un dossier de non-conformité au
 * nom de l'auditeur qui l'a publié, et le soumet au pilote. L'écart voyage par le courtier
 * ({@code EcartDAudit}) : amelioration-service le reçoit sans requête ni jeton de l'auditeur, et
 * agit sous le jeton du service. Sans délégation, le dossier serait créé par le compte de service,
 * sans direction, et nul ne pourrait le soumettre : le moteur réserve cette étape au créateur.
 * Le moteur, appelé à son tour par le service, applique la même délégation à l'ouverture et à la
 * soumission du circuit.</p>
 *
 * <p><b>Ce que la délégation donne, et ce qu'elle ne donne pas.</b> Pendant le geste, le jeton lu
 * par {@link SecurityUtils} porte l'identité, le nom et la direction de la personne : l'attribution
 * (« créé par », historique du circuit) et le cloisonnement par direction sont les siens. Il ne
 * porte <b>aucune autorité ni permission</b> : ni rôle, ni en-tête de passerelle. La personne n'y
 * gagne que ce que le moteur accorde à son seul nom — être le créateur de son dossier.</p>
 *
 * <p>La valeur du jeton reste celle du service : un appel sortant pendant le geste se présente
 * en service, et ne se fait jamais passer pour la personne auprès d'un autre module.</p>
 *
 * <p>Deux entrées, et pas d'autre :</p>
 * <ul>
 *   <li>{@link #pour} dans une requête : l'appelant doit être un compte de service — un utilisateur
 *       ne peut pas emprunter l'identité d'un autre. Les points d'entrée qui l'emploient l'exigent
 *       aussi par {@code @perm.appelDeService()} ;</li>
 *   <li>{@link #pourUnMessage} dans un consommateur du courtier, où il n'y a pas d'appelant : le
 *       service fournit son propre jeton ({@code client_credentials}). Le courtier est interne, et
 *       seuls les services y publient.</li>
 * </ul>
 */
public final class IdentiteDeleguee {

    /** Inscrit dans le jeton délégué : qui a réellement porté le geste. */
    public static final String CLAIM_SERVICE = "delegue_par";

    private static final String PREFIXE_SERVICE = "service-account-";
    private static final String ROLE_SERVICE = "SERVICE_TECHNIQUE";

    private static final ThreadLocal<String> AU_NOM_DE = new ThreadLocal<>();

    private IdentiteDeleguee() {
    }

    /**
     * Exécute {@code geste} au nom de {@code utilisateurId}, dans une requête d'un service.
     *
     * @throws IllegalStateException si l'appelant n'est pas un compte de service
     */
    public static <T> T pour(String utilisateurId, String nom, UUID directionId, Supplier<T> geste) {
        exigerLaPersonne(utilisateurId);
        Jwt service = jetonDeService(SecurityContextHolder.getContext().getAuthentication())
                .orElseThrow(() -> new IllegalStateException(
                        "Seul un compte de service agit au nom d'une personne."));
        return executer(service.getTokenValue(), service.getHeaders(), service.getIssuedAt(), service.getExpiresAt(),
                service.getClaimAsString("preferred_username"), utilisateurId, nom, directionId, geste);
    }

    /**
     * Exécute {@code geste} au nom de {@code utilisateurId}, à la réception d'un message du
     * courtier. {@code jetonDuService} est le jeton {@code client_credentials} du service qui
     * reçoit : c'est lui que porteront ses appels sortants.
     */
    public static <T> T pourUnMessage(String jetonDuService, String utilisateurId, String nom, UUID directionId,
                                      Supplier<T> geste) {
        exigerLaPersonne(utilisateurId);
        if (jetonDuService == null || jetonDuService.isBlank()) {
            throw new IllegalStateException("Sans jeton de service, le message ne peut pas être traité au nom de "
                    + utilisateurId + ".");
        }
        if (SecurityUtils.getJwt() != null) {
            throw new IllegalStateException("Un message se traite hors de toute requête authentifiée.");
        }
        return executer(jetonDuService, Map.of("alg", "none"), null, null, "messagerie", utilisateurId, nom,
                directionId, geste);
    }

    private static void exigerLaPersonne(String utilisateurId) {
        if (utilisateurId == null || utilisateurId.isBlank()) {
            throw new IllegalArgumentException("La délégation désigne la personne au nom de qui agir.");
        }
    }

    private static <T> T executer(String valeurDuJeton, Map<String, Object> entetes, Instant emisLe, Instant expireLe,
                                  String delegant, String utilisateurId, String nom, UUID directionId,
                                  Supplier<T> geste) {
        Jwt delegue = Jwt.withTokenValue(valeurDuJeton)
                .headers(h -> h.putAll(entetes))
                .subject(utilisateurId.strip())
                .claims(c -> {
                    if (emisLe != null) {
                        c.put("iat", emisLe);
                    }
                    if (expireLe != null) {
                        c.put("exp", expireLe);
                    }
                    if (nom != null && !nom.isBlank()) {
                        c.put("name", nom.strip());
                    }
                    if (directionId != null) {
                        c.put("direction_id", directionId.toString());
                    }
                    c.put(CLAIM_SERVICE, delegant == null ? "service" : delegant);
                })
                .build();

        SecurityContext precedent = SecurityContextHolder.getContext();
        SecurityContext contexte = SecurityContextHolder.createEmptyContext();
        contexte.setAuthentication(new JwtAuthenticationToken(delegue, List.of()));
        String auNomDePrecedent = AU_NOM_DE.get();
        SecurityContextHolder.setContext(contexte);
        AU_NOM_DE.set(utilisateurId.strip());
        try {
            return geste.get();
        } finally {
            SecurityContextHolder.setContext(precedent);
            if (auNomDePrecedent == null) {
                AU_NOM_DE.remove();
            } else {
                AU_NOM_DE.set(auNomDePrecedent);
            }
        }
    }

    /** La personne au nom de qui le geste en cours est accompli, s'il l'est par délégation. */
    public static Optional<String> auNomDe() {
        return Optional.ofNullable(AU_NOM_DE.get());
    }

    private static Optional<Jwt> jetonDeService(Authentication authentification) {
        if (!(authentification instanceof JwtAuthenticationToken jeton)) {
            return Optional.empty();
        }
        Jwt jwt = jeton.getToken();
        if (jwt.hasClaim(CLAIM_SERVICE)) {
            // Un jeton déjà délégué ne se délègue pas une seconde fois.
            return Optional.empty();
        }
        String nom = jwt.getClaimAsString("preferred_username");
        boolean service = (nom != null && nom.startsWith(PREFIXE_SERVICE))
                || jeton.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                        .anyMatch(a -> ROLE_SERVICE.equalsIgnoreCase(a) || ("ROLE_" + ROLE_SERVICE).equalsIgnoreCase(a));
        return service ? Optional.of(jwt) : Optional.empty();
    }
}
