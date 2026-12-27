package com.enageo.sgpf.api;

import com.enageo.sgpf.domain.entity.TypeOperation;
import com.enageo.sgpf.repository.TypeOperationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/operation-types")
public class OperationTypeApiController {

    private final TypeOperationRepository repo;

    public OperationTypeApiController(TypeOperationRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    public List<TypeOperation> listOperationTypes() {
        return repo.findAllByOrderByLibelleAsc();
    }
}
