package com.umc9th.bizscan.domain.aiAnalysis.repository;

import com.umc9th.bizscan.domain.aiAnalysis.entity.AnalysisStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisStatusHistoryRepository
    extends JpaRepository<AnalysisStatusHistory, Long> {}
