package com.guitartutorial.service;

import com.guitartutorial.entity.JobStatus;
import com.guitartutorial.entity.JobType;
import com.guitartutorial.entity.ProcessingJob;
import com.guitartutorial.entity.ProcessingStatus;
import com.guitartutorial.repository.ProcessingJobRepository;
import com.guitartutorial.repository.TutorialRepository;
import com.guitartutorial.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class JobServiceIntegrationTest extends IntegrationTest {

    @Autowired
    JobService jobService;
    @Autowired
    ProcessingJobRepository jobRepository;
    @Autowired
    TutorialRepository tutorialRepository;

    @Test
    void jobsInterruptedByARestartAreRunAgain() throws Exception {
        String id = tutorialOnDisk(false);
        ProcessingJob job = new ProcessingJob(id, JobType.SUBTITLES);
        job.markRunning();
        job = jobRepository.save(job);

        jobService.resumeInterruptedJobs();

        ProcessingJob reloaded = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(reloaded.getAttempts()).isEqualTo(2);
        assertThat(tutorialRepository.findById(id).orElseThrow().getSubtitleStatus()).isEqualTo(ProcessingStatus.READY);
    }

    @Test
    void aJobFailsCleanlyWhenItsInputIsMissing() throws Exception {
        String id = tutorialOnDisk(false); // no PDF
        ProcessingJob job = jobService.enqueue(id, JobType.METADATA);
        ProcessingJob reloaded = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(reloaded.getErrorMessage()).isEqualTo("Tutorial has no PDF file");
    }
}
