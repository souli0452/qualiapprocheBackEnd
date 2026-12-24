package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Releve;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ReleveRepository extends JpaRepository<Releve, UUID> {

    List<Releve> findAllByEnjeuIdOrderByDateReleveDescCreatedAtDesc(UUID enjeuId);

    long countByEnjeuIdInAndDateReleveGreaterThanEqual(Collection<UUID> enjeuIds, LocalDate depuis);
}
