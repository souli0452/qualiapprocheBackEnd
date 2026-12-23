package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.MesureIndicateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MesureIndicateurRepository extends JpaRepository<MesureIndicateur, UUID> {

    boolean existsByIndicateurIdAndDateMesure(UUID indicateurId, LocalDate dateMesure);

    MesureIndicateur findFirstByIndicateurIdOrderByDateMesureDesc(UUID indicateurId);

    List<MesureIndicateur> findAllByIndicateurIdOrderByDateMesureDesc(UUID indicateurId);
}
