package org.example.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.example.annotation.AuditAction;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AuditAspect {
    @Around("@annotation(auditAction)")
    public Object audit(
            ProceedingJoinPoint joinPoint,
            AuditAction auditAction
    ) throws Throwable {

        System.out.println("START: " + auditAction.action());

        try {
            return joinPoint.proceed();
        } catch (Exception e) {
            System.out.println("ERROR: " + e.getMessage());
           throw e;
        } finally {
            System.out.println("FINISH");
        }
    }
}