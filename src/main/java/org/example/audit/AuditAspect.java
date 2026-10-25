package org.example.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.example.annotation.AuditAction;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class AuditAspect {
    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    @Around("@annotation(auditAction)")
    public Object audit(
            ProceedingJoinPoint joinPoint,
            AuditAction auditAction
    ) throws Throwable {

        log.info("Audit action started: {}", auditAction.action());

        try {
            return joinPoint.proceed();
        } catch (Exception e) {
            log.error("Audit action failed: {}", auditAction.action(), e);
            throw e;
        } finally {
            log.info("Audit action finished: {}", auditAction.action());
        }
    }
}
