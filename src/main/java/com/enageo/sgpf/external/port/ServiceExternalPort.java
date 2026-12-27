package com.enageo.sgpf.external.port;

import com.enageo.sgpf.external.model.ExternalService;
import java.util.List;
import java.util.Optional;

public interface ServiceExternalPort {
    List<ExternalService> findByProgrammeId(Long programmeId);
    Optional<ExternalService> findById(Long id);
    Optional<ExternalService> findByProgrammeIdAndCode(Long programmeId, String code);
    List<String> findOtherProgrammeCodesByServiceCode(String code, Long excludeProgrammeId);
    ExternalService save(ExternalService service);
}
