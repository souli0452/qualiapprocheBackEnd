package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.RemonteeDeclaree;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RemonteesDeclarees {
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    public void publier(RemonteeDeclaree remontee) {
        boiteDEnvoi.deposer(AdressesMessagerie.REMONTEES_DECLAREES,
                AdressesMessagerie.TYPE_REMONTEE_DECLAREE, remontee);
    }
}
