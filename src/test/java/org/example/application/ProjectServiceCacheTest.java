package org.example.application;

import org.example.domain.Project;
import org.example.dto.response.ProjectResponse;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.example.domain.User;
import org.example.exception.ProjectNotFoundException;
import org.example.mapper.ProjectMapper;
import org.example.mapper.TaskMapper;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringJUnitConfig(ProjectServiceCacheTest.Config.class)
class ProjectServiceCacheTest {
    @Autowired
    private ProjectService projectService;
    @Autowired
    private CacheManager cacheManager;
    @MockitoBean
    private ProjectRepository projectRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private TaskRepository taskRepository;
    @MockitoBean
    private TaskMapper taskMapper;
    @MockitoBean
    private ProjectMapper projectMapper;

    @MockitoBean
    private RedissonClient redissonClient;

    @MockitoBean
    private TransactionTemplate transactionTemplate;

    private Cache cache;

    @BeforeEach
    void clearCache() {
        cache = cacheManager.getCache("projects");
        cache.clear();
    }

    @Test
    void updatesNameAndEvictsOnlyUpdatedProject() {
        Project project = new User("Anna", "anna@example.com").createProject("Old name");
        UUID otherId = UUID.randomUUID();
        cache.put(project.getId(), "cached project");
        cache.put(otherId, "other project");
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));

        projectService.updateProject(project.getId(), " New name ");

        assertThat(project.getName()).isEqualTo("New name");
        assertThat(cache.get(project.getId())).isNull();
        assertThat(cache.get(otherId, String.class)).isEqualTo("other project");
    }

    @Test
    void preservesCacheWhenProjectIsNotFound() {
        UUID projectId = UUID.randomUUID();
        cache.put(projectId, "cached project");
        when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectService.updateProject(projectId, "New name"))
                .isInstanceOf(ProjectNotFoundException.class);

        assertThat(cache.get(projectId, String.class)).isEqualTo("cached project");
    }

    @Test
    void preservesNameAndCacheWhenNameIsInvalid() {
        Project project = new User("Anna", "anna@example.com").createProject("Old name");
        cache.put(project.getId(), "cached project");
        when(projectRepository.findById(project.getId())).thenReturn(Optional.of(project));

        assertThatThrownBy(() -> projectService.updateProject(project.getId(), " "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(project.getName()).isEqualTo("Old name");
        assertThat(cache.get(project.getId(), String.class)).isEqualTo("cached project");
    }

    @Test
    void throwsWhenLockTimesOutAndCacheIsStillEmpty() throws Exception {
        UUID projectId = UUID.randomUUID();
        RLock lock = mock(RLock.class);
        when(redissonClient.getLock("lock:projects:" + projectId)).thenReturn(lock);
        when(lock.tryLock(2, TimeUnit.SECONDS)).thenReturn(false);

        assertThatThrownBy(() -> projectService.getProjectWithLock(projectId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Timed out waiting for project lock: " + projectId);

        verify(lock).tryLock(2, TimeUnit.SECONDS);
        verify(lock, never()).unlock();
        verifyNoInteractions(projectRepository, transactionTemplate);
    }

    @Test
    void returnsCachePopulatedWhileWaitingForLock() throws Exception {
        UUID projectId = UUID.randomUUID();
        ProjectResponse response = new ProjectResponse(projectId, "Cached project", List.of());
        RLock lock = mock(RLock.class);
        when(redissonClient.getLock("lock:projects:" + projectId)).thenReturn(lock);
        when(lock.tryLock(2, TimeUnit.SECONDS)).thenAnswer(invocation -> {
            cache.put(projectId, response);
            return false;
        });

        assertThat(projectService.getProjectWithLock(projectId)).isEqualTo(response);

        verify(lock, never()).unlock();
        verifyNoInteractions(projectRepository, transactionTemplate);
    }

    @Test
    void restoresInterruptFlagWhenLockWaitIsInterrupted() throws Exception {
        UUID projectId = UUID.randomUUID();
        RLock lock = mock(RLock.class);
        when(redissonClient.getLock("lock:projects:" + projectId)).thenReturn(lock);
        when(lock.tryLock(2, TimeUnit.SECONDS)).thenThrow(new InterruptedException("Interrupted"));

        try {
            assertThatThrownBy(() -> projectService.getProjectWithLock(projectId))
                    .isInstanceOf(IllegalStateException.class)
                    .hasCauseInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
            verify(lock, never()).unlock();
            verifyNoInteractions(projectRepository, transactionTemplate);
        } finally {
            Thread.interrupted();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableCaching
    @Import(ProjectService.class)
    static class Config {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager("projects");
        }
    }
}
