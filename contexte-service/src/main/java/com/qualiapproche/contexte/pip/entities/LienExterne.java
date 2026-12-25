package com.qualiapproche.contexte.pip.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LienExterne {

    @Column(name = "lien_url", length = 500)
    private String url;

    @Column(name = "lien_libelle", length = 200)
    private String libelle;

    @Column(name = "lien_type", length = 50)
    private String type;
}
