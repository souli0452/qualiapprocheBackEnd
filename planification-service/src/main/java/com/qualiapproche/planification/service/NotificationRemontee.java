package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.PropositionRemontee;

import java.util.UUID;

public interface NotificationRemontee {

    void aQualifier(PropositionRemontee proposition);

    void horsDelai(PropositionRemontee proposition);

    void ncRattachee(PropositionRemontee proposition, UUID risqueId, String responsableId);
}
