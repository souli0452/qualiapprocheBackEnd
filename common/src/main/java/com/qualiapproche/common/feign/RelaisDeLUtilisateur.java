package com.qualiapproche.common.feign;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.function.Supplier;

/**
 * Ce qu'un appel Feign emporte de la requête en cours : l'identité de l'appelant et ses
 * permissions applicatives.
 *
 * <ul>
 *   <li><b>Le jeton de l'utilisateur</b> s'il y en a un : le service appelé décide selon ses droits
 *       à lui, et l'en tient pour auteur. Sans utilisateur (tâche planifiée), le service se
 *       présente sous son propre nom, par {@link JetonDuService}.</li>
 *   <li><b>{@code X-User-Permissions}</b> et sa signature, que la gateway établit : le service appelé
 *       en tire les permissions que le jeton ne porte pas. La gateway écrase tout en-tête de ce nom
 *       venu du client — ce qui circule ici est ce qu'elle a établi.</li>
 * </ul>
 *
 * <p>Réunit ce que les configurations Feign de chaque service recopiaient. Un service le déclare
 * en bean, avec {@link ApiResponseFeignDecoder}, dans sa propre configuration Feign.</p>
 *
 * <p>{@link #auNomDuService} fait partir les appels d'un geste sous le nom du service, même au
 * milieu d'une requête utilisateur : pour un calcul dont le résultat ne doit pas dépendre de
 * qui l'a déclenché.</p>
 */
public class RelaisDeLUtilisateur implements RequestInterceptor {

    private static final String PERMISSIONS = "X-User-Permissions";
    private static final String SIGNATURE = "X-User-Permissions-Signature";

    private static final ThreadLocal<Boolean> AU_NOM_DU_SERVICE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private final JetonDuService jetonDuService;

    public RelaisDeLUtilisateur(JetonDuService jetonDuService) {
        this.jetonDuService = jetonDuService;
    }

    /** Exécute {@code geste} en faisant partir ses appels sous le nom du service, sans les permissions de l'utilisateur. */
    public static <T> T auNomDuService(Supplier<T> geste) {
        Boolean avant = AU_NOM_DU_SERVICE.get();
        AU_NOM_DU_SERVICE.set(Boolean.TRUE);
        try {
            return geste.get();
        } finally {
            AU_NOM_DU_SERVICE.set(avant);
        }
    }

    @Override
    public void apply(RequestTemplate gabarit) {
        if (AU_NOM_DU_SERVICE.get()) {
            String jeton = jetonDuService.obtenir();
            if (jeton != null) {
                gabarit.header("Authorization", "Bearer " + jeton);
            }
            return;
        }
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        if (authentification instanceof JwtAuthenticationToken jeton) {
            gabarit.header("Authorization", "Bearer " + jeton.getToken().getTokenValue());
        } else {
            String jeton = jetonDuService.obtenir();
            if (jeton != null) {
                gabarit.header("Authorization", "Bearer " + jeton);
            }
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
            String permissions = servlet.getRequest().getHeader(PERMISSIONS);
            if (permissions != null && !permissions.isBlank()) {
                gabarit.header(PERMISSIONS, permissions);
                String signature = servlet.getRequest().getHeader(SIGNATURE);
                if (signature != null) {
                    gabarit.header(SIGNATURE, signature);
                }
            }
        }
    }
}
