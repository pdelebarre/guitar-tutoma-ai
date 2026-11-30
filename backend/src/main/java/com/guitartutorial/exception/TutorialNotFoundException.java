package com.guitartutorial.exception;

public class TutorialNotFoundException extends ResourceNotFoundException {

    public TutorialNotFoundException(String tutorialId) {
        super("Tutorial not found: " + tutorialId);
        with("tutorialId", tutorialId);
    }
}
