package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LienContexteRepository extends JpaRepository<LienContexte, UUID> {

    List<LienContexte> findAllByDirectionIdAndElementTypeAndElementIdAndObsoleteFalse(
            UUID directionId, TypeElementRO elementType, UUID elementId);

    List<LienContexte> findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(UUID directionId, UUID enjeuId);

    List<LienContexte> findAllByDirectionIdAndPartieInteresseeIdAndObsoleteFalse(
            UUID directionId, UUID partieInteresseeId);

    List<LienContexte> findAllByDirectionIdAndExigencePiIdAndObsoleteFalse(UUID directionId, UUID exigencePiId);

    boolean existsByDirectionIdAndElementTypeAndElementIdAndEnjeuIdAndObsoleteFalse(
            UUID directionId, TypeElementRO elementType, UUID elementId, UUID enjeuId);

    boolean existsByDirectionIdAndElementTypeAndElementIdAndPartieInteresseeIdAndObsoleteFalse(
            UUID directionId, TypeElementRO elementType, UUID elementId, UUID partieInteresseeId);

    boolean existsByDirectionIdAndElementTypeAndElementIdAndExigencePiIdAndObsoleteFalse(
            UUID directionId, TypeElementRO elementType, UUID elementId, UUID exigencePiId);

    List<LienContexte> findAllByDirectionIdAndEnjeuIdIsNotNullAndObsoleteFalse(UUID directionId);

    long countByDirectionId(UUID directionId);
}
