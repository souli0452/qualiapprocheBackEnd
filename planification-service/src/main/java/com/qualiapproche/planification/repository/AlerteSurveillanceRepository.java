package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.AlerteSurveillance;
import com.qualiapproche.planification.enumeration.StatutAlerteSurveillance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlerteSurveillanceRepository extends JpaRepository<AlerteSurveillance, UUID> {

    Optional<AlerteSurveillance> findByCleUnicite(String cleUnicite);

    List<AlerteSurveillance> findAllByDirectionIdAndStatutOrderByCreatedAtDesc(UUID directionId, StatutAlerteSurveillance statut);
}
