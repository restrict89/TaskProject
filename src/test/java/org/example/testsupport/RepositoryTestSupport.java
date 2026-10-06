package org.example.testsupport;

import org.example.domain.User;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.UUID;

public final class RepositoryTestSupport {
    private RepositoryTestSupport() {
    }

    public static UserRepository userRepository(User user) {
        return repositoryProxy(UserRepository.class, invocation -> {
            String methodName = invocation.method().getName();
            if (methodName.equals("findById")) {
                UUID userId = (UUID) invocation.arguments()[0];
                return user.getId().equals(userId)
                        ? Optional.of(user)
                        : Optional.empty();
            }
            throw new UnsupportedOperationException(methodName);
        });
    }

    public static TaskRepository unusedTaskRepository() {
        return repositoryProxy(TaskRepository.class, invocation -> {
            throw new UnsupportedOperationException(invocation.method().getName());
        });
    }

    public static <T> T repositoryProxy(
            Class<T> repositoryType,
            RepositoryInvocationHandler handler
    ) {
        InvocationHandler invocationHandler = (proxy, method, arguments) -> {
            if (method.getDeclaringClass() == Object.class) {
                return method.invoke(handler, arguments);
            }
            return handler.invoke(new RepositoryInvocation(method, arguments));
        };

        return repositoryType.cast(Proxy.newProxyInstance(
                repositoryType.getClassLoader(),
                new Class<?>[]{repositoryType},
                invocationHandler
        ));
    }

    @FunctionalInterface
    public interface RepositoryInvocationHandler {
        Object invoke(RepositoryInvocation invocation) throws Throwable;
    }

    public record RepositoryInvocation(Method method, Object[] arguments) {
    }
}
