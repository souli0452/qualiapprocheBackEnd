package com.qualiapproche.planification.repository;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.planification.entities.ActionDuRegistre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Ce que les dépôts des deux familles d'actions ont en commun. */
@NoRepositoryBean
public interface ActionDuRegistreRepository<A extends ActionDuRegistre>
        extends JpaRepository<A, UUID>, JpaSpecificationExecutor<A> {

    List<A> findAllByStatutIn(Collection<StatutAction> statuts);

    List<A> findAllByDirectionIdAndResponsableIdAndStatutNotOrderByDateEcheanceAsc(UUID directionId, UUID responsableId,
                                                                                   StatutAction statut);

    boolean existsByDirectionIdAndNumero(UUID directionId, String numero);
}
