/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.OnDailyReset;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNevitAdventTimeChange;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVoteSystemInfo;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRecommendationRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * @author Mobius
 */
@Slf4j
@Component
@SingleWriter
public class DailyResetManager {
    private static DailyResetManager instance;

    private static final int[] RESET_SKILLS = {
        2510, // Wondrous Cubic
        22180, // Wondrous Cubic - 1 time use
    };

    private static final int DAILY_RECOMMENDATIONS = 20;
    private static final long RECOMMENDATION_BONUS_TIME_MS = 3_600_000;

    /**
     * In-flight mark of the reset of offline characters' rows: a character load waits for it, so it never reads the
     * rows the reset is about to change.
     */
    public static final UUID OFFLINE_RESET_ID = AggregateIds.named("daily-reset");

    private final CharacterSkillSaveRepository skillSaveRepository;
    private final CharacterRecommendationRepository recommendationRepository;
    private final BackgroundQueries queries;
    private final PlayerPersistenceManager persistence;

    public DailyResetManager(
            CharacterSkillSaveRepository skillSaveRepository,
            CharacterRecommendationRepository recommendationRepository,
            BackgroundQueries queries,
            PlayerPersistenceManager persistence) {
        this.skillSaveRepository = skillSaveRepository;
        this.recommendationRepository = recommendationRepository;
        this.queries = queries;
        this.persistence = persistence;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        final ZonedDateTime now = ZonedDateTime.now(ClockBridge.wallClock());
        final ZonedDateTime todayResetTime = now.with(LocalTime.of(6, 30));
        final long nextResetTime = (todayResetTime.isBefore(now) ? todayResetTime.plusDays(1) : todayResetTime)
                .toInstant()
                .toEpochMilli();
        final long currentTime = ClockBridge.wallMillis();

        final Calendar calendar = ClockBridge.calendar();
        calendar.set(Calendar.HOUR_OF_DAY, 6);
        calendar.set(Calendar.MINUTE, 30);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        final long currentResetTime = calendar.getTimeInMillis();

        if ((currentTime < currentResetTime)
                || (GlobalVariablesManager.getInstance().getLong(GlobalVariablesManager.DAILY_TASK_RESET, 0)
                        > currentResetTime)) {
            log.info("Next schedule at {}.", DateFormatUtils.format(nextResetTime, "dd/MM/yyyy HH:mm:ss"));
        } else {
            log.info("Daily task will run now.");
            // Offline traders and players restored after the startup pass must read their rows reset.
            onReset(this::resetOfflineRows);
        }

        final long startDelay = Math.max(0, nextResetTime - currentTime);
        WorldPartition.loop()
                .scheduleAtFixedRate(
                        () -> onReset(this::resetOfflineRowsOffTheLoop), startDelay, 86400000, TimeUnit.MILLISECONDS);
    }

    private void onReset(Consumer<Set<UUID>> resetOfflineRows) {
        log.info("Starting reset of daily tasks...");

        GlobalVariablesManager.getInstance().set(GlobalVariablesManager.DAILY_TASK_RESET, ClockBridge.wallMillis());

        final Calendar calendar = ClockBridge.calendar();
        if (calendar.get(Calendar.DAY_OF_WEEK) == Calendar.WEDNESDAY) {
            clanLeaderApply();
        }

        final Set<UUID> busy = WorldPartition.loadedCharacters().busy();
        final List<CharacterAggregate> held = heldCharacters(busy);
        final Set<UUID> spared = new HashSet<>(busy);
        held.forEach(character -> spared.add(character.id()));
        resetOfflineRows.accept(spared);
        resetDailySkills(busy, held);
        resetNevit();
        resetRecommends(busy, held);

        if (EventDispatcher.getInstance().hasListener(EventType.ON_DAILY_RESET)) {
            EventDispatcher.getInstance().notifyEvent(new OnDailyReset());
        }

        log.info("Daily tasks reset completed.");
    }

    private void clanLeaderApply() {
        for (Clan clan : ClanTable.getInstance().getClans()) {
            if (clan.getNewLeaderId() != 0) {
                final ClanMember member = clan.getClanMember(clan.getNewLeaderId());
                if (member == null) {
                    continue;
                }

                clan.setNewLeader(member);
            }
        }

        log.info("Clan leaders have been updated.");
    }

    /**
     * Settled characters held in memory (in the world, offline, or saving their logout): their own save writes the
     * reset, so the bulk statements spare them.
     */
    private static List<CharacterAggregate> heldCharacters(Set<UUID> busy) {
        final List<CharacterAggregate> held = new ArrayList<>();
        for (Aggregate aggregate : WorldPartition.writeBehind().aggregates()) {
            if ((aggregate instanceof CharacterAggregate character) && !busy.contains(character.id())) {
                held.add(character);
            }
        }
        return held;
    }

    private void resetOfflineRowsOffTheLoop(Set<UUID> spared) {
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        inFlight.tryBegin(OFFLINE_RESET_ID);
        queries.run(
                () -> {
                    resetOfflineRows(spared);
                    return OFFLINE_RESET_ID;
                },
                WorldPartition::offer,
                inFlight::end,
                failure -> {
                    log.error("Daily reset of offline characters not written", failure);
                    inFlight.end(OFFLINE_RESET_ID);
                });
    }

    // Each reset commits on its own: a failed skill reset still resets the recommendations.
    private void resetOfflineRows(Set<UUID> spared) {
        try {
            for (int skillId : RESET_SKILLS) {
                skillSaveRepository.deleteSkillOfOfflineCharacters(skillId, spared);
            }
        } catch (DataAccessException e) {
            log.error("Could not reset daily skill reuse", e);
        }
        try {
            recommendationRepository.resetDaily(
                    DAILY_RECOMMENDATIONS, RECOMMENDATION_BONUS_TIME_MS, DAILY_RECOMMENDATIONS, spared);
        } catch (DataAccessException e) {
            log.error("Could not reset Recommendations System", e);
        }
    }

    private void resetDailySkills(Set<UUID> busy, List<CharacterAggregate> held) {
        for (CharacterAggregate character : held) {
            resetDailyReuse(character.player());
        }

        whenSettled(busy, DailyResetManager::resetDailyReuse, characterId -> {
            for (int skillId : RESET_SKILLS) {
                skillSaveRepository.deleteSkill(characterId, skillId);
            }
        });

        log.info("Daily skill reuse cleaned.");
    }

    private static void resetDailyReuse(Player player) {
        for (int skillId : RESET_SKILLS) {
            final Skill skill = SkillData.getInstance().getSkill(skillId, 1);
            if ((skill != null) && player.hasSkillReuse(skill.getReuseHashCode())) {
                player.removeTimeStamp(skill);
            }
        }
    }

    private void resetNevit() {
        if (!PlayerConfig.NEVIT_ENABLED) {
            return;
        }

        for (Player player : World.getPlayers()) {
            if ((player == null) || !player.isOnline()) {
                continue;
            }

            player.getVariables().set("hunting_time", 0);
            player.sendPacket(new ExNevitAdventTimeChange(0, true));
        }
    }

    private void resetRecommends(Set<UUID> busy, List<CharacterAggregate> held) {
        for (CharacterAggregate character : held) {
            resetRecommendations(character.player());
        }

        whenSettled(
                busy,
                DailyResetManager::resetRecommendations,
                characterId -> recommendationRepository.resetDaily(
                        characterId, DAILY_RECOMMENDATIONS, RECOMMENDATION_BONUS_TIME_MS, DAILY_RECOMMENDATIONS));

        if (PlayerConfig.NEVIT_ENABLED) {
            for (Player player : World.getPlayers()) {
                if (player != null) {
                    player.stopNevitHourglassTask();
                    player.startNevitHourglassTask();
                }
            }
        }
    }

    private static void resetRecommendations(Player player) {
        player.setRecomLeft(DAILY_RECOMMENDATIONS);
        player.setRecomHave(player.getRecomHave() - DAILY_RECOMMENDATIONS);
        player.setRecoBonusTimeLeftMs(RECOMMENDATION_BONUS_TIME_MS);
        player.sendPacket(new ExVoteSystemInfo(player));
        player.broadcastUserInfo();
    }

    // The bulk statement spared busy characters; a reset applied after the build would lower the count twice.
    private void whenSettled(Set<UUID> busy, Consumer<Player> inWorld, Consumer<UUID> absent) {
        for (UUID characterId : busy) {
            // A character whose handle is gone is out of memory: its rows are written as an absent character's.
            IdManager.getInstance()
                    .findHandle(characterId)
                    .ifPresentOrElse(
                            handle -> persistence.applyToCharacter(handle, inWorld, absent),
                            () -> queries.run(
                                    () -> {
                                        absent.accept(characterId);
                                        return characterId;
                                    },
                                    WorldPartition::offer,
                                    written -> {},
                                    failure -> log.error(
                                            "Daily reset of character {} not written", characterId, failure)));
        }
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static DailyResetManager getInstance() {
        WorldPartition.assertOwner();
        final DailyResetManager current = instance;
        if (current == null) {
            throw new IllegalStateException("DailyResetManager is used before the Spring context created it.");
        }
        return current;
    }
}
