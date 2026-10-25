package org.example.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.example.annotation.AuditAction;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

@Component
public class AuditBeanPostProcessor implements BeanPostProcessor {
    private static final Logger log = LoggerFactory.getLogger(AuditBeanPostProcessor.class);


    @Override
    public Object postProcessAfterInitialization(
            Object bean,
            String beanName
    ) {
        for (Method method : bean.getClass().getMethods()) {
            AuditAction annotation =
                    method.getAnnotation(AuditAction.class);

            if (annotation != null) {
                log.debug("Audit method registered: {}.{} action={}",
                        beanName, method.getName(), annotation.action());
            }
        }

        return bean;
    }
}
