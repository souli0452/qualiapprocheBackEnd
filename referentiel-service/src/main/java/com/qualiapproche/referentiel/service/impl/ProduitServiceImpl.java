package com.qualiapproche.referentiel.service.impl;

import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.qualiapproche.common.dto.ProduitDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Produit;
import com.qualiapproche.referentiel.entities.mappers.ProduitMapper;
import com.qualiapproche.referentiel.repository.ProduitRepository;
import com.qualiapproche.referentiel.repository.ProduitSpecification;
import com.qualiapproche.referentiel.service.ProduitService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProduitServiceImpl implements ProduitService {

    /** Le tri ne survit que sur ces champs ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of(
            "libelleProduit", "descriptionProduit", "createdAt", "updateAt");

    private final ProduitRepository produitRepository;
    private final ProduitMapper produitMapper;

    @Override
    public ProduitDto create(ProduitDto produitDto) {
        Produit produit = produitMapper.toEntity(produitDto);
        return produitMapper.toDto(produitRepository.save(produit));
    }

    @Override
    public ProduitDto update(ProduitDto produitDto) {
        return produitRepository.findById(produitDto.getId()).map(produitExisted -> {
            produitMapper.updateEntityFromDto(produitDto, produitExisted);
            return produitMapper.toDto(produitRepository.save(produitExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucun Produit trouvé."));
    }

    @Override
    public Page<ProduitDto> allProduits(String recherche, Pageable pageable) {
        return produitRepository.findAll(ProduitSpecification.de(recherche),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(produitMapper::toDto);
    }

    @Override
    public ProduitDto getProduitById(UUID id) {
        if (produitRepository.existsById(id)) {
            return produitMapper.toDto(produitRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Ce produit n'existe pas.");
        }
    }

    @Override
    public void delete(UUID id) {
        if (produitRepository.existsById(id)) {
            produitRepository.deleteById(id);
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Ce produit n'existe pas.");
        }
    }
}
