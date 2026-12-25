package com.qualiapproche.contexte.pip.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProcessusRef {

    @Column(name = "processus_id")
    private UUID processusId;

    @Column(name = "processus_code", length = 20)
    private String processusCode;

    @Column(name = "processus_libelle", length = 200)
    private String processusLibelle;
}
