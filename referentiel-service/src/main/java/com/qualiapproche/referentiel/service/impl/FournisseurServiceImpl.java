package com.qualiapproche.referentiel.service.impl;

import com.qualiapproche.common.dto.CrictereEvaluationDto;
import com.qualiapproche.common.dto.FournisseurDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.CrictereEvaluation;
import com.qualiapproche.referentiel.entities.Fournisseur;
import com.qualiapproche.referentiel.entities.mappers.CritereEvaluationMapper;
import com.qualiapproche.referentiel.entities.mappers.FounisseurMapper;
import com.qualiapproche.referentiel.repository.CrictereEvaluationRepository;
import com.qualiapproche.referentiel.repository.FournisseurRepository;
import com.qualiapproche.referentiel.repository.FournisseurSpecification;
import com.qualiapproche.referentiel.service.FournisseurService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;


@RequiredArgsConstructor
@Service
public class FournisseurServiceImpl implements FournisseurService {
    /** Le tri ne survit que sur ces champs ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of(
            "nom", "adresse", "telephone", "email", "siteWeb", "contactPrincipal", "statut",
            "createdAt", "updateAt");

    private final FournisseurRepository fournisseurRepository;
    private final FounisseurMapper founisseurMapper;
    private final CritereEvaluationMapper critereEvaluationMapper;
    private final CrictereEvaluationRepository crictereEvaluationRepository;

    @Override
    public FournisseurDto create(FournisseurDto fournisseurDto) {
        Fournisseur fournisseur = founisseurMapper.toEntity(fournisseurDto);
        return founisseurMapper.toDto(fournisseurRepository.save(fournisseur));
    }

    @Override
    public FournisseurDto update(FournisseurDto fournisseurDto) {
        return fournisseurRepository.findById(fournisseurDto.getId()).map(fournisseurExisted -> {
            founisseurMapper.updateEntityFromDto(fournisseurDto, fournisseurExisted);
            return founisseurMapper.toDto(fournisseurRepository.save(fournisseurExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucun fournisseur trouvé."));
    }

    @Override
    public Page<FournisseurDto> allFournisseurs(String recherche, Pageable pageable) {
        return fournisseurRepository.findAll(FournisseurSpecification.de(recherche),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(founisseurMapper::toDto);
    }

    @Override
    public FournisseurDto getFounisseurById(UUID id) {
        if (fournisseurRepository.existsById(id)) {
            return founisseurMapper.toDto(fournisseurRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Ce fournisseur n'existe pas.");

        }
    }

    @Override
    public List<CrictereEvaluationDto> assignCriteresToFournisseur(UUID fournisseurId, List<UUID> critereEvaluationIds) {
        Fournisseur fournisseur = fournisseurRepository.findById(fournisseurId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fournisseur n'existe pas."));

        List<CrictereEvaluation> criteresEvaluation = critereEvaluationIds.stream()
                .map(id -> crictereEvaluationRepository.findById(id)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Critère d'évaluation n'existe pas.")))
                .peek(critere -> critere.setFournisseur(fournisseur))
                .collect(Collectors.toList());

        List<CrictereEvaluation> savedCriteres = crictereEvaluationRepository.saveAll(criteresEvaluation);
        return critereEvaluationMapper.toDtos(savedCriteres);
    }


    @Override
    public Fournisseur getFournisseurWithCriteres(UUID fournisseurId) {
        Fournisseur fournisseur = fournisseurRepository.findByIdWithCriteres(fournisseurId);
        if (fournisseur == null) {
            throw new RuntimeException("Fournisseur n'existe pas.");
        }
        return fournisseur;
    }


    @Override
    public void delete(UUID id) {
        Fournisseur fournisseur = fournisseurRepository.getReferenceById(id);
        fournisseurRepository.delete(fournisseur);
    }
}
