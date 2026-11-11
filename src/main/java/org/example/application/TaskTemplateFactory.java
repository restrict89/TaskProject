package org.example.application;

import org.example.domain.TaskTemplate;

public interface TaskTemplateFactory {

    TaskTemplate createBugFixTemplate();

    TaskTemplate createFeatureTemplate();
}
