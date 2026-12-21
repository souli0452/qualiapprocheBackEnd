package com.qualiapproche.planification.remontee;

import java.util.UUID;

public interface NotificationRemontee {

    void aQualifier(PropositionRemontee proposition);

    void horsDelai(PropositionRemontee proposition);

    void ncRattachee(PropositionRemontee proposition, UUID risqueId, String responsableId);
}
