/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.altar;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartySettings;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import org.mockito.MockedStatic;

/** What a quest with an altar needs around it in a test: who comes, what they say and what chance draws. */
public final class AltarStage implements AutoCloseable {
    private static final int REACH_OF_A_PARTY = 1_600;

    public final Bag bag = spy(new Bag());
    public final Quests quests = spy(new Quests());
    public final Spawns spawns = mock(Spawns.class);
    public final Speech speech = mock(Speech.class);
    public final ScriptPlay play;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final MockedStatic<ClockBridge> clock;
    private final List<Attackable> came = new ArrayList<>();
    private final float leastBefore = NpcConfig.RAID_MIN_RESPAWN_MULTIPLIER;
    private final float mostBefore = NpcConfig.RAID_MAX_RESPAWN_MULTIPLIER;
    private final ChangedSetting<PartySettings> party =
            ChangedSetting.of(GameSettings.PARTY, "range=" + REACH_OF_A_PARTY);

    private int draw;
    private boolean longest;
    private int people;

    public AltarStage(Function<AltarStage, Script> script) {
        ServerValuesFixture.startEmpty();
        NpcConfig.RAID_MIN_RESPAWN_MULTIPLIER = 1;
        NpcConfig.RAID_MAX_RESPAWN_MULTIPLIER = 1;
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(random.nextInt(anyInt())).thenAnswer(_ -> draw);
        when(random.nextLong(anyLong(), anyLong()))
                .thenAnswer(call -> longest ? call.<Long>getArgument(1) - 1 : call.<Long>getArgument(0));
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        try {
            play = new ScriptPlay(script.apply(this));
        } catch (RuntimeException | AssertionError e) {
            clock.close();
            throw e;
        }

        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            Lives.begin(npc);
            came.add(npc);
            return npc;
        });
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    when(npc.isDecayed()).thenReturn(true);
                    Lives.end(npc);
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    public Player person(int level) {
        final Player player = play.player();
        final int id = ++people;
        when(player.getObjectId()).thenReturn(id);
        when(player.getLevel()).thenReturn(level);
        return player;
    }

    public static void formAParty(Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }

    /** All of this kind that have come, also those who are gone. */
    public List<Attackable> came(int npcId) {
        return came.stream().filter(npc -> npc.getId() == npcId).toList();
    }

    public void drawNext(int number) {
        draw = number;
    }

    /** The longest time chance can draw, not the shortest. */
    public void drawLongest() {
        longest = true;
    }

    /** The death, and the news of the kill that follows it. */
    public void slay(Player killer, Attackable boss) {
        when(boss.isDead()).thenReturn(true);
        play.die(boss);
        play.kill(killer, boss);
    }

    /** One by one: a leap of the clock is one look at whether they fight. */
    public void passMinutes(int minutes) {
        for (int minute = 0; minute < minutes; minute++) {
            play.pass(Duration.ofMinutes(1));
        }
    }

    public static void comeAgainIn(String quest, Duration time) {
        WorldLoopExtension.runInPass(
                () -> ServerValue.named(quest, "comesAt").set(ClockBridge.wallMillis() + time.toMillis()));
    }

    @Override
    public void close() {
        play.close();
        clock.close();
        NpcConfig.RAID_MIN_RESPAWN_MULTIPLIER = leastBefore;
        NpcConfig.RAID_MAX_RESPAWN_MULTIPLIER = mostBefore;
        party.close();
    }
}
