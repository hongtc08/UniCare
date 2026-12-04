package com.unicare.domain.repository;

import com.unicare.domain.entity.Dass21AiAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface Dass21AiAnalysisRepository extends JpaRepository<Dass21AiAnalysis, Long> {

    Optional<Dass21AiAnalysis> findByDass21ResultId(Long dass21ResultId);
}
