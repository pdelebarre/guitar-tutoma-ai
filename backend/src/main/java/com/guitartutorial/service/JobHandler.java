package com.guitartutorial.service;

import com.guitartutorial.entity.JobType;

/** Does the work of one job type. Throwing marks the job as failed with the message. */
public interface JobHandler {

    JobType type();

    void run(String tutorialId) throws Exception;
}
