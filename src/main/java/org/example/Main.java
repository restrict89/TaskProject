package org.example;

import org.example.domain.MutableUser;
import org.example.domain.User;

import java.util.*;

public class Main {
    public static void main(String[] args) {
        System.out.println(greeting());

        // Day 2
        UUID id = UUID.randomUUID();
        User user1 =
                new User(id, "Anna", "anna@example.com");

        User user2 =
                new User(id, "Anna", "anna@example.com");

        System.out.println(user1 == user2);
        System.out.println(user1.equals(user2));

        System.out.println(user1.hashCode());
        System.out.println(user2.hashCode());

        Set<User> users = new HashSet<>();

        users.add(user1);
        users.add(user2);

        System.out.println(users.size());

        Map<User, String> roles = new HashMap<>();
        roles.put(user1, "ADMIN");
        System.out.println(roles.get(user2));

        MutableUser mutableUser =
                new MutableUser("old@example.com");

        Set<MutableUser> mutableUsers = new HashSet<>();

        mutableUsers.add(mutableUser);
        System.out.println(mutableUsers.contains(mutableUser));
        mutableUser.changeEmail("new@example.com");
        System.out.println(mutableUsers.contains(mutableUser));
    }

    public static String greeting() {
        return "Hello, world!";
    }
}
