package com.guitartutorial.repository;

import com.guitartutorial.entity.JobStatus;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.ProcessingJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProcessingJobRepository extends JpaRepository<ProcessingJob, Long> {

    Optional<ProcessingJob> findFirstByTutorialIdAndTypeOrderByIdDesc(String tutorialId, JobType type);

    List<ProcessingJob> findByTutorialIdOrderByIdDesc(String tutorialId);

    List<ProcessingJob> findByStatusInOrderByIdAsc(Collection<JobStatus> statuses);
}
