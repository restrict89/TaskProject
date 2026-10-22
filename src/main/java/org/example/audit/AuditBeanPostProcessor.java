package org.example.audit;

import org.example.annotation.AuditAction;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

@Component
public class AuditBeanPostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(
            Object bean,
            String beanName
    ) {
        for (Method method : bean.getClass().getMethods()) {
            AuditAction annotation =
                    method.getAnnotation(AuditAction.class);

            if (annotation != null) {
                System.out.println(
                        beanName + "." + method.getName()
                                + ": " + annotation.action()
                );
            }
        }

        return bean;
    }
}