package org.example;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;

import java.util.*;

public class CollectionsDemo {
    public static void main(String[] args) {
        List<User> users = List.of(
                new User("Anna", "anna1@example.com"),
                new User("Kate", "kate@example.com"),
                new User("John", "john@example.com"),
                new User("Anna", "anna2@example.com"),
                new User("Bob", "bob@example.com")
        );

        System.out.println("Original order:");
        printUsers(users);

        List<User> sortedByName = new ArrayList<>(users);
        sortedByName.sort(Comparator.comparing(User::getName));

        System.out.println();
        System.out.println("Sorted by name:");
        printUsers(sortedByName);

        List<User> sortedByEmail = new ArrayList<>(users);
        sortedByEmail.sort(Comparator.comparing(User::getEmail));

        System.out.println();
        System.out.println("Sorted by email:");
        printUsers(sortedByEmail);

        List<User> sortedByNameAndEmail = new ArrayList<>(users);
        sortedByNameAndEmail.sort(Comparator.comparing(User::getName)
                .thenComparing(User::getEmail));

        System.out.println();
        System.out.println("Sorted by name ASC, then email ASC:");
        printUsers(sortedByNameAndEmail);

        User owner = new User("Owner", "owner@example.com");
        Project project = owner.createProject("Collections demo");

        Task firstTask = project.addTask("Write domain model", "");
        Task secondTask = project.addTask("Review service layer", "");
        Task thirdTask = project.addTask("Prepare demo", "");
        Task fourthTask = project.addTask("Commit changes", "");

        secondTask.startProgress();
        thirdTask.startProgress();
        thirdTask.complete();

        List<Task> tasks = List.of(firstTask, secondTask, thirdTask, fourthTask);

        User firstUser = first(users);
        Task firstDemoTask = first(tasks);

        System.out.println();
        System.out.println("First user:");
        System.out.println(firstUser.getName() + " <" + firstUser.getEmail() + ">");

        System.out.println();
        System.out.println("First task:");
        System.out.println(firstDemoTask.getTitle());

        List<Task> copiedTasks = new ArrayList<>();
        addAllTasks(tasks, copiedTasks);

        System.out.println();
        System.out.println("Copied tasks count:");
        System.out.println(copiedTasks.size());

        Map<TaskStatus, List<Task>> tasksByStatus = new EnumMap<>(TaskStatus.class);
        for (Task task : tasks) {
            tasksByStatus
                    .computeIfAbsent(
                            task.getStatus(),
                            status -> new ArrayList<>()
                    )
                    .add(task);
        }

        System.out.println();
        System.out.println("Tasks by status:");
        printTasksByStatus(tasksByStatus);
    }

    private static void printUsers(List<User> users) {
        for (User user : users) {
            System.out.println(user.getName() + " <" + user.getEmail() + ">");
        }
    }

    private static void printTasksByStatus(Map<TaskStatus, List<Task>> tasksByStatus) {
        for (TaskStatus status : TaskStatus.values()) {
            System.out.println(status + " ->");
            for (Task task : tasksByStatus.get(status)) {
                System.out.println("  " + task.getTitle());
            }
        }
    }

    static <T> T first(List<T> items) {
        Objects.requireNonNull(items, "items");

        if (items.isEmpty()) {
            throw new NoSuchElementException("items must not be empty");
        }

        return items.getFirst();
    }

    static void addAllTasks(
            List<? extends Task> source,
            List<? super Task> destination
    ) {
        for (Task task : source) {
            destination.add(task);
        }
    }
}
