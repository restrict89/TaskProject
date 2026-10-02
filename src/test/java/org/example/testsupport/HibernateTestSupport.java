package org.example.testsupport;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.User;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

public final class HibernateTestSupport {
    private HibernateTestSupport() {
    }

    public static SessionFactory sessionFactory() {
        Configuration configuration = new Configuration();
        configuration.addAnnotatedClass(User.class);
        configuration.addAnnotatedClass(Project.class);
        configuration.addAnnotatedClass(Task.class);
        configuration.setProperties(PostgresTestSupport.hibernateSettings());

        return configuration.buildSessionFactory();
    }
}
