package com.qualiapproche.contexte.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity(name = "PipSerieNumero")
@Table(name = "pip_serie_numero")
@Getter
@NoArgsConstructor
public class SerieNumeroPI {

    @Id
    @Column(name = "cle", length = 80, nullable = false)
    private String cle;

    @Column(name = "valeur", nullable = false)
    private long valeur;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public SerieNumeroPI(String cle) {
        this.cle = cle;
        this.valeur = 0L;
    }

    public long incrementerEtObtenir() {
        this.valeur++;
        return this.valeur;
    }
}
