package org.example.application.concurency;

import lombok.extern.slf4j.Slf4j;
import org.example.application.concurency.dto.ProjectInfo;
import org.example.application.concurency.dto.ProjectSummary;
import org.example.domain.Project;
import org.example.domain.User;
import org.example.exception.ProjectNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.repository.ProjectRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
public class TaskMetricsService {
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    private final ExecutorService taskExecutor;
    private final TransactionTemplate readOnlyTransactionTemplate;

    private final AtomicInteger processedTasks = new AtomicInteger();

    public TaskMetricsService(
            ProjectRepository projectRepository,
            UserRepository userRepository,
            @Qualifier("taskExecutor") ExecutorService taskExecutor,
            @Qualifier("readOnlyTransactionTemplate") TransactionTemplate readOnlyTransactionTemplate
    ) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.taskExecutor = taskExecutor;
        this.readOnlyTransactionTemplate = readOnlyTransactionTemplate;
    }


    public void taskCompleted() {
        processedTasks.incrementAndGet();
    }

    public int getProcessedTasks() {
        return processedTasks.get();
    }


    public CompletableFuture<ProjectSummary> getProjectSummary(
            UUID projectId,
            UUID ownerId
    ) {
        CompletableFuture<ProjectInfo> projectFuture =
                CompletableFuture.supplyAsync(
                        () -> readOnlyTransactionTemplate.execute(status -> {
                            Project project = projectRepository.findById(projectId)
                                    .orElseThrow(
                                            () -> new ProjectNotFoundException(projectId)
                                    );

                            return new ProjectInfo(
                                    project.getId(),
                                    project.getName()
                            );
                        }),
                        taskExecutor
                ).whenComplete((project, ex) -> {
                    if (ex != null) {
                        log.error("Failed to load project: {}", projectId, ex);
                    }
                });

        CompletableFuture<String> ownerFuture =
                CompletableFuture.supplyAsync(
                        () -> readOnlyTransactionTemplate.execute(status -> {
                            User owner = userRepository.findById(ownerId)
                                    .orElseThrow(
                                            () -> new UserNotFoundException(ownerId)
                                    );

                            return owner.getName();
                        }),
                        taskExecutor
                ).whenComplete((ownerName, ex) -> {
                    if (ex != null) {
                        log.error("Failed to load owner", ex);
                    }
                });

        return projectFuture.thenCombine(
                ownerFuture,
                (project, ownerName) -> new ProjectSummary(
                        project.id(),
                        project.name(),
                        ownerName
                )
        );
    }
}
