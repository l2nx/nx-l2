/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.BirthdayCharacter;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharacterBirthdayManagerTest {
    private static final Instant NOW = Instant.parse("2027-01-15T08:00:00Z");
    private static final UUID FIRST = UUID.fromString("01a00000-0000-7000-8000-0000000000b1");
    private static final UUID SECOND = UUID.fromString("01a00000-0000-7000-8000-0000000000b2");
    private static final int GIFT = 22187;

    private final CharacterRepository repository = mock(CharacterRepository.class);
    private final BackgroundQueries queries = mock(BackgroundQueries.class);
    private final WorldMail worldMail = mock(WorldMail.class);
    private final CharacterBirthdayManager manager = new CharacterBirthdayManager(repository, queries, worldMail);

    private int previousGift;
    private String previousSubject;
    private String previousText;

    @BeforeEach
    void setUp() {
        previousGift = GeneralConfig.ALT_BIRTHDAY_GIFT;
        previousSubject = GeneralConfig.ALT_BIRTHDAY_MAIL_SUBJECT;
        previousText = GeneralConfig.ALT_BIRTHDAY_MAIL_TEXT;
        GeneralConfig.ALT_BIRTHDAY_GIFT = GIFT;
        GeneralConfig.ALT_BIRTHDAY_MAIL_SUBJECT = "Happy Birthday!";
        GeneralConfig.ALT_BIRTHDAY_MAIL_TEXT = " Dear $c1, you are $s1 today. ";
        doAnswer(call -> {
                    call.<Consumer<Object>>getArgument(2)
                            .accept(call.<Supplier<?>>getArgument(0).get());
                    return null;
                })
                .when(queries)
                .run(any(), any(), any());
    }

    @AfterEach
    void restoreConfig() {
        GeneralConfig.ALT_BIRTHDAY_GIFT = previousGift;
        GeneralConfig.ALT_BIRTHDAY_MAIL_SUBJECT = previousSubject;
        GeneralConfig.ALT_BIRTHDAY_MAIL_TEXT = previousText;
    }

    @Nested
    class SendGifts {
        @Test
        void sendGifts_shouldSendTheGiftMail_keyedByCharacterAndAnniversaryYear() {
            when(repository.findBirthdays(NOW)).thenReturn(List.of(birthday(FIRST, "Alice")));

            WorldLoopExtension.runInPass(() -> manager.sendGifts(NOW));

            final ArgumentCaptor<SystemMail> mail = ArgumentCaptor.captor();
            verify(worldMail).sendSystem(mail.capture(), any());
            assertThat(mail.getValue())
                    .isEqualTo(SystemMail.builder()
                            .receiverId(FIRST)
                            .type(MailType.BIRTHDAY)
                            .subject("Happy Birthday!")
                            .body("Dear Alice, you are 1 today.")
                            .items(List.of(NewItem.builder()
                                    .itemTemplateId(GIFT)
                                    .count(1)
                                    .build()))
                            .idempotencyKey(UUID.fromString("cb84ceaa-4c88-5af8-87c7-67902da9952f"))
                            .build());
        }

        @Test
        void sendGifts_shouldSendNoBody_whenTheTextIsBlank() {
            GeneralConfig.ALT_BIRTHDAY_MAIL_TEXT = "   ";
            when(repository.findBirthdays(NOW)).thenReturn(List.of(birthday(FIRST, "Alice")));

            WorldLoopExtension.runInPass(() -> manager.sendGifts(NOW));

            verify(worldMail).sendSystem(argThat(mail -> mail.body() == null), any());
        }

        @Test
        void sendGifts_shouldStillSendTheOthers_whenOneCharacterFails() {
            when(repository.findBirthdays(NOW)).thenReturn(List.of(birthday(FIRST, "Alice"), birthday(SECOND, "Bob")));
            doThrow(new IllegalStateException("broken"))
                    .when(worldMail)
                    .sendSystem(argThat(mail -> FIRST.equals(mail.receiverId())), any());

            WorldLoopExtension.runInPass(() -> manager.sendGifts(NOW));

            verify(worldMail).sendSystem(argThat(mail -> SECOND.equals(mail.receiverId())), any());
        }
    }

    private static BirthdayCharacter birthday(UUID id, String name) {
        return BirthdayCharacter.builder().id(id).name(name).age(1).year(2027).build();
    }
}
