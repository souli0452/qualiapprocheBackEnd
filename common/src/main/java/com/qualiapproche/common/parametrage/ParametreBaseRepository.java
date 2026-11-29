package com.qualiapproche.common.parametrage;

import org.springframework.data.repository.NoRepositoryBean;

import java.util.Optional;
import java.util.UUID;

/** Une liste de choix codifiée : retrouvée aussi par son code, unique dans la direction. */
@NoRepositoryBean
public interface ParametreBaseRepository<E extends ParametreBase> extends ParametrageParDirectionRepository<E> {

    Optional<E> findByDirectionIdAndCode(UUID directionId, String code);

    boolean existsByDirectionId(UUID directionId);
}
