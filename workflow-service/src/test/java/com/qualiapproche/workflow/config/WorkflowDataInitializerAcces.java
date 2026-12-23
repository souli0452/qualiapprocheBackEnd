package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.Workflow;

/** Ouvre aux tests des autres paquets le circuit livré, que l'initialiseur garde pour le sien. */
public final class WorkflowDataInitializerAcces {

    private WorkflowDataInitializerAcces() {
    }

    public static Workflow circuitRisque() {
        return WorkflowDataInitializer.circuitRisqueParDefaut();
    }

    public static Workflow circuitRevueRisque() {
        return WorkflowDataInitializer.circuitRevueRisque();
    }
}
