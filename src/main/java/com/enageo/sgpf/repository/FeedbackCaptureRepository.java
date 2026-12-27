package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.FeedbackCapture;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FeedbackCaptureRepository extends JpaRepository<FeedbackCapture, Long> {
    List<FeedbackCapture> findAllByOrderByDateCreationDesc();
}
