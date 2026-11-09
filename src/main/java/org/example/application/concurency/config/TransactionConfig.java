package org.example.application.concurency.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class TransactionConfig {

    @Bean
    @Primary
    public TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }

    @Bean
    public TransactionTemplate readOnlyTransactionTemplate(
            PlatformTransactionManager transactionManager
    ) {
        TransactionTemplate template =
                new TransactionTemplate(transactionManager);

        template.setReadOnly(true);

        template.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRED
        );

        return template;
    }
}
