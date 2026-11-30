package com.guitartutorial.service;

import com.guitartutorial.config.JobExecutorConfig;
import com.guitartutorial.dto.JobDto;
import com.guitartutorial.entity.JobStatus;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.ProcessingJob;
import com.guitartutorial.entity.ProcessingStatus;
import com.guitartutorial.repository.ProcessingJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Queues and runs background jobs. Jobs are persisted, so their state survives restarts
 * (interrupted jobs are re-queued at startup), clients can poll it, and a failure stays
 * failed until someone explicitly asks for a retry.
 */
@Service
public class JobService {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    private final ProcessingJobRepository jobRepository;
    private final TutorialCatalogService catalog;
    private final TaskExecutor executor;
    private final Map<JobType, JobHandler> handlers = new EnumMap<>(JobType.class);

    public JobService(ProcessingJobRepository jobRepository,
                      TutorialCatalogService catalog,
                      @Qualifier(JobExecutorConfig.JOB_EXECUTOR) TaskExecutor executor,
                      List<JobHandler> handlers) {
        this.jobRepository = jobRepository;
        this.catalog = catalog;
        this.executor = executor;
        handlers.forEach(h -> this.handlers.put(h.type(), h));
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(10)
    public void resumeInterruptedJobs() {
        List<ProcessingJob> pending = jobRepository.findByStatusInOrderByIdAsc(
                List.of(JobStatus.PENDING, JobStatus.RUNNING));
        for (ProcessingJob job : pending) {
            if (job.getStatus() == JobStatus.RUNNING) {
                job.requeue();
                jobRepository.save(job);
            }
            log.info("Resuming {} job {} for tutorial '{}'", job.getType(), job.getId(), job.getTutorialId());
            submit(job.getId());
        }
    }

    /**
     * Queues a job unless one of the same type is already queued or running for this
     * tutorial, in which case that one is returned.
     */
    public synchronized ProcessingJob enqueue(String tutorialId, JobType type) {
        Optional<ProcessingJob> latest = jobRepository.findFirstByTutorialIdAndTypeOrderByIdDesc(tutorialId, type);
        if (latest.isPresent() && latest.get().getStatus().isActive()) {
            return latest.get();
        }
        ProcessingJob job = jobRepository.save(new ProcessingJob(tutorialId, type));
        catalog.updateStatus(tutorialId, type, ProcessingStatus.PENDING);
        log.info("Queued {} job {} for tutorial '{}'", type, job.getId(), tutorialId);
        submitAfterCommit(job.getId());
        // With a synchronous executor the job has already finished: return its final state.
        return jobRepository.findById(job.getId()).orElse(job);
    }

    public Optional<ProcessingJob> latest(String tutorialId, JobType type) {
        return jobRepository.findFirstByTutorialIdAndTypeOrderByIdDesc(tutorialId, type);
    }

    public List<JobDto> history(String tutorialId) {
        return jobRepository.findByTutorialIdOrderByIdDesc(tutorialId).stream().map(JobDto::from).toList();
    }

    private void submitAfterCommit(Long jobId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    submit(jobId);
                }
            });
        } else {
            submit(jobId);
        }
    }

    private void submit(Long jobId) {
        try {
            executor.execute(() -> run(jobId));
        } catch (TaskRejectedException e) {
            log.warn("Job queue is full; job {} failed", jobId);
            jobRepository.findById(jobId).ifPresent(job -> finish(job, "Job queue is full, please retry later"));
        }
    }

    void run(Long jobId) {
        ProcessingJob job = jobRepository.findById(jobId).orElse(null);
        if (job == null || job.getStatus() != JobStatus.PENDING) {
            return;
        }
        JobHandler handler = handlers.get(job.getType());
        job.markRunning();
        jobRepository.save(job);
        catalog.updateStatus(job.getTutorialId(), job.getType(), ProcessingStatus.RUNNING);
        log.info("Running {} job {} for tutorial '{}'", job.getType(), jobId, job.getTutorialId());

        try {
            if (handler == null) {
                throw new IllegalStateException("No handler for job type " + job.getType());
            }
            handler.run(job.getTutorialId());
            finish(job, null);
        } catch (Exception e) {
            log.warn("{} job {} for tutorial '{}' failed: {}",
                    job.getType(), jobId, job.getTutorialId(), e.getMessage(), e);
            finish(job, e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
    }

    private void finish(ProcessingJob job, String error) {
        if (error == null) {
            job.markSucceeded();
        } else {
            job.markFailed(error);
        }
        jobRepository.save(job);
        catalog.updateStatus(job.getTutorialId(), job.getType(),
                error == null ? ProcessingStatus.READY : ProcessingStatus.FAILED);
    }
}
