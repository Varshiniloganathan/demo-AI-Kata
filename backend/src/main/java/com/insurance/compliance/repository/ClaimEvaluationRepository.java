package com.insurance.compliance.repository;

import com.insurance.compliance.entity.ClaimEvaluationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimEvaluationRepository extends JpaRepository<ClaimEvaluationEntity, Long> {

    List<ClaimEvaluationEntity> findAllByOrderByEvaluatedAtDescIdDesc();
}
