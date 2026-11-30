package com.qualiapproche.planification.pilotage.alerte;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AlertePilotageRepository extends JpaRepository<AlertePilotage, UUID> {

    List<AlertePilotage> findAllByDirectionIdAndStructureIdAndStatutIn(UUID directionId, UUID structureId,
                                                                      Collection<StatutAlerte> statuts);

    List<AlertePilotage> findAllByStatutAndNotifieeFalse(StatutAlerte statut);
}
