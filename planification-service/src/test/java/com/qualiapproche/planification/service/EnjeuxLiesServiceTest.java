package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EnjeuxLiesServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final LienContexteRepository liens = mock(LienContexteRepository.class);
    private final EnjeuRefRepository enjeux = mock(EnjeuRefRepository.class);
    private final RisqueRepository risques = mock(RisqueRepository.class);
    private final EnjeuxLiesService service = new EnjeuxLiesService(liens, enjeux, risques, mock(OpportuniteRepository.class),
            mock(ReglagesRisquesService.class), mock(LienContexteService.class));

    private EnjeuRef enjeu() {
        EnjeuRef e = new EnjeuRef();
        e.setId(UUID.randomUUID());
        e.setIdExterne(UUID.randomUUID().toString());
        e.setLibelle("ENJ-2026-002 — Facturation");
        when(enjeux.findByDirectionIdAndIdExterne(DIRECTION, e.getIdExterne())).thenReturn(Optional.of(e));
        return e;
    }

    private LienContexte lien(EnjeuRef enjeu, UUID risque) {
        LienContexte l = new LienContexte();
        l.setEnjeuId(enjeu.getId());
        l.setElementType(TypeElementRO.RISQUE);
        l.setElementId(risque);
        return l;
    }

    @Test
    @DisplayName("Fusion d'enjeux : les liens passent à celui qui demeure, sans doubler ceux qu'il porte déjà")
    void transfert() {
        EnjeuRef absorbe = enjeu();
        EnjeuRef cible = enjeu();
        UUID commun = UUID.randomUUID();
        LienContexte enDouble = lien(absorbe, commun);
        LienContexte propre = lien(absorbe, UUID.randomUUID());
        when(liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(DIRECTION, absorbe.getId())).thenReturn(List.of(enDouble, propre));
        when(liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(DIRECTION, cible.getId())).thenReturn(List.of(lien(cible, commun)));

        service.transferer(DIRECTION, UUID.fromString(absorbe.getIdExterne()), UUID.fromString(cible.getIdExterne()));

        assertThat(propre.getEnjeuId()).isEqualTo(cible.getId());
        assertThat(enDouble.isObsolete()).isTrue();
    }

    @Test
    @DisplayName("Un enjeu inconnu du registre ne reçoit pas de liens ; sans lien à transférer, rien n'est refusé")
    void inconnu() {
        EnjeuRef absorbe = enjeu();
        UUID vers = UUID.randomUUID();
        service.transferer(DIRECTION, UUID.fromString(absorbe.getIdExterne()), vers);

        when(liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(DIRECTION, absorbe.getId()))
                .thenReturn(List.of(lien(absorbe, UUID.randomUUID())));
        assertThatThrownBy(() -> service.transferer(DIRECTION, UUID.fromString(absorbe.getIdExterne()), vers))
                .hasMessageContaining("pas connu");
    }

    @Test
    @DisplayName("Un risque d'une autre direction n'existe pas pour celle-ci")
    void cloisonnement() {
        Risque risque = new Risque();
        risque.setDirectionId(UUID.randomUUID());
        when(risques.findById(any())).thenReturn(Optional.of(risque));

        assertThatThrownBy(() -> service.element(TypeElementRO.RISQUE, UUID.randomUUID(), DIRECTION)).hasMessageContaining("Aucun risque");
    }
}
