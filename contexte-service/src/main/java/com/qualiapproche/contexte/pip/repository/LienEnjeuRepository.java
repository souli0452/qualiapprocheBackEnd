package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.LienEnjeu;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LienEnjeuRepository extends JpaRepository<LienEnjeu, UUID> {

    List<LienEnjeu> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId);

    List<LienEnjeu> findByEnjeuIdAndDirectionId(UUID enjeuId, UUID directionId);

    boolean existsByPartieInteresseeIdAndEnjeuIdAndDirectionId(UUID partieInteresseeId, UUID enjeuId, UUID directionId);
}
