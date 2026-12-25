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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.mail.MailType;
import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.engine.mail.SystemMailResult;
import app.l2nx.highfive.character.BirthdaySettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.BirthdayCharacter;
import com.github.f4b6a3.uuid.UuidCreator;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class CharacterBirthdayManager {
    private static CharacterBirthdayManager instance;

    private final CharacterRepository characterRepository;
    private final BackgroundQueries queries;
    private final WorldMail worldMail;

    public CharacterBirthdayManager(
            CharacterRepository characterRepository, BackgroundQueries queries, WorldMail worldMail) {
        this.characterRepository = characterRepository;
        this.queries = queries;
        this.worldMail = worldMail;
        instance = this;
    }

    /**
     * The selection runs off the loop; the mails are submitted from the world loop.
     */
    public void sendGifts(Instant now) {
        WorldPartition.assertOwner();
        queries.run(() -> characterRepository.findBirthdays(now), WorldPartition::offer, this::send);
    }

    private void send(List<BirthdayCharacter> characters) {
        int submitted = 0;
        for (BirthdayCharacter character : characters) {
            try {
                worldMail.sendSystem(gift(character), outcome -> {
                    if (outcome.result() != SystemMailResult.SENT) {
                        log.warn("Birthday gift to {} not sent: {}", character.id(), outcome);
                    }
                });
                submitted++;
            } catch (RuntimeException e) {
                log.error("Birthday gift to {} not submitted", character.id(), e);
            }
        }
        log.info("{} of {} birthday gifts submitted.", submitted, characters.size());
    }

    private static SystemMail gift(BirthdayCharacter character) {
        final BirthdaySettings settings = GameSettings.BIRTHDAY.get();
        return SystemMail.builder()
                .receiverId(character.id())
                .type(MailType.BIRTHDAY)
                .subject(settings.subject())
                .body(StringUtils.trimToNull(settings.text()
                        .replace("$c1", character.name())
                        .replace("$s1", Integer.toString(character.age()))))
                .items(List.of(NewItem.builder()
                        .itemTemplateId(settings.gift())
                        .count(1)
                        .build()))
                .idempotencyKey(giftKey(character))
                .build();
    }

    /** A repeated selection sends a character one gift per anniversary. */
    private static UUID giftKey(BirthdayCharacter character) {
        return UuidCreator.getNameBasedSha1(character.id(), MailType.BIRTHDAY.name() + " " + character.year());
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static CharacterBirthdayManager getInstance() {
        WorldPartition.assertOwner();
        final CharacterBirthdayManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CharacterBirthdayManager is used before the Spring context created it.");
        }
        return current;
    }
}
