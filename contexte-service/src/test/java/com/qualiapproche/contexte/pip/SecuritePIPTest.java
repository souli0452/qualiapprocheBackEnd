package com.qualiapproche.contexte.pip;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.controller.PartieInteresseeController;
import com.qualiapproche.contexte.pip.controller.UrlsPIP;
import com.qualiapproche.contexte.pip.service.PartieInteresseeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Securite commune active : PipSecurityConfig supprimee, SecurityConfig prend le relais.
 *
 * <p>Sans la correction (PipSecurityConfig presente) : la chaine personnalisee remplace la
 * commune ; les endpoints PIP acceptent les requetes non authentifiees et le mode
 * sans-session est absent. Avec la correction : toute requete PIP sans jeton → 401.</p>
 */
@WebMvcTest(PartieInteresseeController.class)
class SecuritePIPTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    PartieInteresseeService service;

    @MockBean(name = "perm")
    PermissionChecker perm;

    // -------------------------------------------------------------------------
    // La classe PipSecurityConfig ne doit plus exister
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("PipSecurityConfig supprimee : la configuration commune SecurityConfig prend le relais")
    void pipSecurityConfigNExistePas() {
        assertThatCode(() -> Class.forName("com.qualiapproche.contexte.config.PipSecurityConfig"))
                .isInstanceOf(ClassNotFoundException.class);
    }

    // -------------------------------------------------------------------------
    // Sans jeton → 401
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/v1/pip/parties sans jeton → 401 Unauthorized")
    void accesSansJetonRefuseSurListePI() throws Exception {
        mvc.perform(get(UrlsPIP.PARTIES))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/pip/exigences sans jeton → 401 Unauthorized")
    void accesSansJetonRefuseSurExigences() throws Exception {
        mvc.perform(get(UrlsPIP.EXIGENCES))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/pip/revues sans jeton → 401 Unauthorized")
    void accesSansJetonRefuseSurRevues() throws Exception {
        mvc.perform(get(UrlsPIP.REVUES))
                .andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------------
    // Avec jeton valide → 200 OK
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/v1/pip/parties avec jeton valide → 200 OK")
    void accesAvecJetonAccepteSurListePI() throws Exception {
        when(service.lister(anyBoolean(), any())).thenReturn(Page.empty());
        when(perm.canRead(any())).thenReturn(true);

        mvc.perform(get(UrlsPIP.PARTIES).with(jwt()))
                .andExpect(status().isOk());
    }
}
