package org.example.application;

import org.example.dto.response.ProjectResponse;
import org.example.exception.ProjectNotFoundException;
import org.redisson.api.RedissonClient;
import org.example.repository.ProjectRepository;
import org.example.repository.UserRepository;
import org.example.testsupport.TestRsaKeyConfig;
import org.example.testsupport.UserTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.timeout;

@SpringBootTest
@Testcontainers
@ActiveProfiles("event-test")
@Import(TestRsaKeyConfig.class)
class ProjectServiceCacheIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired
    private ProjectService projectService;

    @MockitoSpyBean
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private CacheManager cacheManager;

    @MockitoSpyBean
    private RedissonClient redissonClient;

    @Test
    void shouldLoadProjectOnlyOnceForConcurrentCacheMisses() throws Exception {
        UUID projectId = transactionTemplate.execute(status -> {
            var owner = userRepository.save(UserTestSupport.testUser(
                    "Owner", "lock-" + UUID.randomUUID() + "@example.com"));
            var project = owner.createProject("Locked project");
            project.addTask("Task", "Map tasks inside the transaction");
            return projectRepository.save(project).getId();
        });
        Cache cache = cacheManager.getCache("projects");
        cache.clear();
        String lockKey = "lock:projects:" + projectId;
        var gate = redissonClient.getLock(lockKey);
        gate.lock();
        clearInvocations(projectRepository, redissonClient);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> projectService.getProjectWithLock(projectId));
            var second = executor.submit(() -> projectService.getProjectWithLock(projectId));
            // Both requests must miss the cache before either can populate it.
            verify(redissonClient, timeout(5000).times(2)).getLock(lockKey);
            gate.unlock();

            ProjectResponse response = first.get(10, TimeUnit.SECONDS);
            assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(response);
            assertThat(response.id()).isEqualTo(projectId);
            assertThat(response.tasks()).hasSize(1);
            assertThat(cache.get(projectId, ProjectResponse.class)).isEqualTo(response);
            assertThat(projectService.getProjectWithLock(projectId)).isEqualTo(response);
            verify(projectRepository, times(1)).findById(projectId);
            verify(redissonClient, times(2)).getLock(lockKey);
            assertThat(gate.isLocked()).isFalse();
        } finally {
            if (gate.isHeldByCurrentThread()) {
                gate.unlock();
            }
            executor.shutdownNow();
        }
    }

    @Test
    void shouldReleaseProjectLockWhenProjectIsMissing() {
        UUID projectId = UUID.randomUUID();

        assertThatThrownBy(() -> projectService.getProjectWithLock(projectId))
                .isInstanceOf(ProjectNotFoundException.class);

        assertThat(cacheManager.getCache("projects").get(projectId)).isNull();
        assertThat(redissonClient.getLock("lock:projects:" + projectId).isLocked()).isFalse();
    }

    @Test
    void shouldReturnCachedProjectWithoutSecondDatabaseLookup() {
        UUID projectId = transactionTemplate.execute(status -> {
            var owner = userRepository.save(UserTestSupport.testUser(
                    "Owner", "cache-" + UUID.randomUUID() + "@example.com"));
            var project = owner.createProject("Cached project");
            project.addTask("Cached task", "Verify nested DTO serialization");
            return projectRepository.save(project).getId();
        });

        assertThat(cacheManager).isInstanceOf(RedisCacheManager.class);
        Cache cache = cacheManager.getCache("projects");
        assertThat(cache).isNotNull();
        cache.clear();
        clearInvocations(projectRepository);

        var first = projectService.getProject(projectId);
        var second = projectService.getProject(projectId);
        assertThat(cache.get(projectId)).isNotNull();

        assertThat(first.id()).isEqualTo(projectId);
        assertThat(first.tasks()).hasSize(1);
        assertThat(second).isEqualTo(first);
        verify(projectRepository, times(1)).findById(projectId);
    }

    @Test
    void shouldEvictProjectCacheAfterUpdate() {
        // Arrange
        UUID projectId = transactionTemplate.execute(status -> {
            var owner = userRepository.save(UserTestSupport.testUser(
                    "Owner", "cache-" + UUID.randomUUID() + "@example.com"));
            return projectRepository.save(owner.createProject("Original")).getId();
        });

        assertThat(cacheManager).isInstanceOf(RedisCacheManager.class);
        Cache cache = cacheManager.getCache("projects");
        assertThat(cache).isNotNull();
        cache.clear();

        ProjectResponse original = projectService.getProject(projectId);
        assertThat(original.name()).isEqualTo("Original");
        assertThat(cache.get(projectId, ProjectResponse.class)).isEqualTo(original);

        // Act
        projectService.updateProject(projectId, "Updated");

        // Assert eviction before another read can repopulate Redis.
        assertThat(cache.get(projectId)).isNull();
        clearInvocations(projectRepository);

        ProjectResponse updated = projectService.getProject(projectId);
        ProjectResponse cached = projectService.getProject(projectId);

        assertThat(cached).isEqualTo(updated);
        assertThat(updated.id()).isEqualTo(projectId);
        assertThat(updated.name()).isEqualTo("Updated");
        assertThat(cache.get(projectId, ProjectResponse.class)).isEqualTo(updated);
        verify(projectRepository, times(1)).findById(projectId);
    }
}
