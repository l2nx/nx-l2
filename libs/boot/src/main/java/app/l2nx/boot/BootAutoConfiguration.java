/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@AutoConfiguration
public class BootAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    public ServerExit serverExit(ApplicationContext context) {
        return new ServerExit(context);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(LoggerContext.class)
    static class Logging {
        @Bean
        @ConditionalOnMissingBean
        LogQueues logQueues() {
            return new LogQueues(((LoggerContext) LogManager.getContext(false)).getConfiguration());
        }
    }
}
