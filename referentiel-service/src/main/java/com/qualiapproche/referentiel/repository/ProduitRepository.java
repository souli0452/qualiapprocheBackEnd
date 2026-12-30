package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Produit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface ProduitRepository extends JpaRepository<Produit, UUID>,
        JpaSpecificationExecutor<Produit> {
}
