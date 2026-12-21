package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.amelioration.service.DeclarationRemonteeService;
import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RemonteeTraitee;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RemonteesTraiteesTest {
    private final DeclarationRemonteeService service = mock(DeclarationRemonteeService.class);
    @SuppressWarnings("unchecked")
    private final Dedoublonnage<MessageTraite> dedoublonnage = mock(Dedoublonnage.class);
    private final LecteurDeMessages lecteur = mock(LecteurDeMessages.class);
    private final RemonteesTraitees reception = new RemonteesTraitees(service, dedoublonnage, lecteur);

    @Test
    void premiereLivraison_appliqueLeRetour() {
        RemonteeTraitee retour = retour();
        when(dedoublonnage.premiereLivraison("m-1")).thenReturn(true);

        reception.recevoir(retour, "m-1");

        verify(service).appliquerRetour(retour);
    }

    @Test
    void livraisonEnDouble_neRejouePasLeRetour() {
        when(dedoublonnage.premiereLivraison("m-1")).thenReturn(false);

        reception.recevoir(retour(), "m-1");

        verifyNoInteractions(service);
    }

    @Test
    void retourIncomplet_estEcarteSansConsommerLaTraceDeDedoublonnage() {
        reception.recevoir(RemonteeTraitee.builder().decision(DecisionRemontee.REJETE).build(), "m-2");

        verify(dedoublonnage, never()).premiereLivraison("m-2");
        verifyNoInteractions(service);
    }

    private RemonteeTraitee retour() {
        return RemonteeTraitee.builder().declarationId(UUID.randomUUID()).nonConformiteId(UUID.randomUUID())
                .decision(DecisionRemontee.INTEGRE).build();
    }
}
