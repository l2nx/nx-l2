/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.PersistenceAutoConfiguration;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.ValueTransactions;
import app.l2nx.engine.mail.repository.MailAttachmentRepository;
import app.l2nx.engine.mail.repository.MailRepository;
import app.l2nx.engine.mail.repository.MailWriter;
import app.l2nx.engine.mail.repository.ReplayedRows;
import app.l2nx.engine.mail.system.MailExpiry;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportSelector;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.jdbc.core.simple.JdbcClient;

@AutoConfiguration(
        after = {PersistenceAutoConfiguration.class, TaskSchedulingAutoConfiguration.class},
        afterName = "org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration")
@ConditionalOnBean({
    MailParticipants.class,
    MailItems.class,
    MailItemStore.class,
    ValueTransactions.class,
    ValueTransactionSubmitter.class,
    BackgroundQueries.class,
    JdbcClient.class
})
@EnableConfigurationProperties(MailSettings.class)
@Import({
    DefaultMailService.class,
    MailRepository.class,
    MailAttachmentRepository.class,
    MailWriter.class,
    ReplayedRows.class,
    MailExpiry.class,
    MailAutoConfiguration.CommandHandlers.class
})
public class MailAutoConfiguration {
    /** The handlers are package-private in {@code command/}, which holds only commands and handlers: named here. */
    static final class CommandHandlers implements ImportSelector {
        private static final String COMMAND = MailAutoConfiguration.class.getPackageName() + ".command.";

        @Override
        public String[] selectImports(AnnotationMetadata metadata) {
            return Stream.of(
                            "CancelMailHandler",
                            "DeleteReceivedMailHandler",
                            "DeleteSentMailHandler",
                            "ListMailableItemsHandler",
                            "ListReceivedMailHandler",
                            "ListSentMailHandler",
                            "OpenReceivedMailHandler",
                            "OpenSentMailHandler",
                            "ReceiveAttachmentsHandler",
                            "ReturnMailHandler",
                            "SendMailHandler")
                    .map(handler -> COMMAND + handler)
                    .toArray(String[]::new);
        }
    }
}
