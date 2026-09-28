package org.example;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;

import java.util.*;
import java.util.stream.Collectors;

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
        firstTask.assignTo(users.get(0));

        Task secondTask = project.addTask("Review service layer", "");
        secondTask.assignTo(users.get(1));
        secondTask.startProgress();

        Task thirdTask = project.addTask("Prepare demo", "");
        thirdTask.assignTo(users.get(2));
        thirdTask.startProgress();
        thirdTask.complete();

        Task fourthTask = project.addTask("Commit changes", "");
        fourthTask.assignTo(users.get(3));

        Task fifthTask = project.addTask("Write collection examples", "");
        fifthTask.assignTo(users.get(4));
        fifthTask.startProgress();

        Task sixthTask = project.addTask("Clean up package structure", "");
        sixthTask.assignTo(owner);
        sixthTask.startProgress();
        sixthTask.complete();

        List<Task> tasks = List.of(
                firstTask,
                secondTask,
                thirdTask,
                fourthTask,
                fifthTask,
                sixthTask
        );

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

        List<Task> completedTasks = doneTasks(tasks);

        System.out.println();
        System.out.println("Done tasks:");
        printTasks(completedTasks);

        long doneTasksCount = countDoneTasks(tasks);

        System.out.println();
        System.out.println("Done tasks count:");
        System.out.println(doneTasksCount);

        List<String> todoTaskTitles = todoTaskTitles(tasks);

        System.out.println();
        System.out.println("TODO task titles:");
        printStrings(todoTaskTitles);

        List<String> assignedTitles = assignedTaskTitles(tasks);

        System.out.println();
        System.out.println("Assigned task titles sorted by title:");
        printStrings(assignedTitles);

        List<Task> annaTasks = tasksForUser(tasks, users.get(0));

        System.out.println();
        System.out.println("Tasks for " + users.get(0).getName() + ":");
        printTasks(annaTasks);

        System.out.println();
        printFirstInProgressTitle(tasks);

        Map<TaskStatus, List<Task>> tasksByStatus = tasksByStatus(tasks);

        System.out.println();
        System.out.println("Tasks by status:");
        printTasksByStatus(tasksByStatus);

        Map<TaskStatus, List<Task>> tasksGroupByStatus = groupByStatus(tasks);

        System.out.println();
        System.out.println("Tasks by status (stream):");
        printTasksByStatus(tasksGroupByStatus);

        Map<TaskStatus, Long> taskCountsByStatus = countByStatus(tasks);

        System.out.println();
        System.out.println("Task count by status:");
        printTaskCountByStatus(taskCountsByStatus);

        Map<User, List<Task>> tasksByAssignee = groupByAssignee(tasks);

        System.out.println();
        System.out.println("Tasks by assignee:");
        printTasksByAssignee(tasksByAssignee);

        Map<TaskStatus, List<String>> taskTitlesByStatus = titlesByStatus(tasks);

        System.out.println();
        System.out.println("Task titles by status:");
        printTaskTitlesByStatus(taskTitlesByStatus);
    }

    private static void printUsers(List<User> users) {
        for (User user : users) {
            System.out.println(user.getName() + " <" + user.getEmail() + ">");
        }
    }

    private static void printTasks(List<Task> tasks) {
        for (Task task : tasks) {
            System.out.println(task.getTitle() + " - " + task.getAssignee().getName());
        }
    }

    private static void printStrings(List<String> values) {
        for (String value : values) {
            System.out.println(value);
        }
    }

    private static void printTasksByStatus(Map<TaskStatus, List<Task>> tasksByStatus) {
        for (TaskStatus status : TaskStatus.values()) {
            System.out.println(status + " ->");
            for (Task task : tasksByStatus.get(status)) {
                System.out.println("  " + task.getTitle() + " - " + task.getAssignee().getName());
            }
        }
    }

    private static void printTaskCountByStatus(Map<TaskStatus, Long> countsByStatus) {
        for (TaskStatus status : TaskStatus.values()) {
            System.out.println(status + " -> " + countsByStatus.getOrDefault(status, 0L));
        }
    }

    private static void printTaskTitlesByStatus(Map<TaskStatus, List<String>> titlesByStatus) {
        for (TaskStatus status : TaskStatus.values()) {
            System.out.println(status + " ->");
            for (String title : titlesByStatus.getOrDefault(status, List.of())) {
                System.out.println("  " + title);
            }
        }
    }

    private static void printTasksByAssignee(Map<User, List<Task>> tasksByAssignee) {
        for (Map.Entry<User, List<Task>> entry : tasksByAssignee.entrySet()) {
            System.out.println(entry.getKey().getName() + " ->");
            for (Task task : entry.getValue()) {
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

    static List<Task> doneTasks(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .filter(task -> task.getStatus() == TaskStatus.DONE)
                .toList();
    }

    static List<String> todoTaskTitles(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .filter(task -> task.getStatus() == TaskStatus.TODO)
                .map(Task::getTitle)
                .toList();
    }

    static List<Task> tasksForUser(List<Task> tasks, User user) {
        Objects.requireNonNull(tasks, "tasks");
        Objects.requireNonNull(user, "user");

        return tasks.stream()
                .filter(task -> Objects.equals(task.getAssignee(), user))
                .toList();
    }

    static long countDoneTasks(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .filter(task -> task.getStatus() == TaskStatus.DONE)
                .count();
    }

    static Optional<Task> findFirstInProgress(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .filter(task -> task.getStatus() == TaskStatus.IN_PROGRESS)
                .findFirst();
    }

    static void printFirstInProgressTitle(List<Task> tasks) {
        findFirstInProgress(tasks)
                .map(Task::getTitle)
                .ifPresentOrElse(
                        title -> System.out.println("First IN_PROGRESS task: " + title),
                        () -> System.out.println("No IN_PROGRESS task found")
                );
    }

    static List<String> assignedTaskTitles(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .filter(task -> task.getAssignee() != null)
                .sorted(Comparator.comparing(Task::getTitle))
                .map(Task::getTitle)
                .toList();
    }

    static Map<TaskStatus, List<Task>> tasksByStatus(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        Map<TaskStatus, List<Task>> result = new EnumMap<>(TaskStatus.class);
        for (Task task : tasks) {
            result
                    .computeIfAbsent(
                            task.getStatus(),
                            status -> new ArrayList<>()
                    )
                    .add(task);
        }
        return result;
    }

    static Map<TaskStatus, List<Task>> groupByStatus(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .collect(Collectors.groupingBy(Task::getStatus,
                        () -> new EnumMap<>(TaskStatus.class),
                        Collectors.toList()));
    }

    static Map<TaskStatus, Long> countByStatus(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .collect(Collectors.groupingBy(Task::getStatus,
                        Collectors.counting()));
    }

    static Map<User, List<Task>> groupByAssignee(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .filter(task -> task.getAssignee() != null)
                .collect(
                        Collectors.groupingBy(
                                Task::getAssignee,
                                Collectors.collectingAndThen(
                                        Collectors.toCollection(ArrayList::new),
                                        list -> {
                                            list.sort(Comparator.comparing(Task::getTitle));
                                            return list;
                                        }
                                )));
    }

    static Map<TaskStatus, List<String>> titlesByStatus(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");

        return tasks.stream()
                .collect(Collectors.groupingBy(Task::getStatus,
                        () -> new EnumMap<>(TaskStatus.class),
                        Collectors.mapping(Task::getTitle, Collectors.toList())
                ));
    }
}
