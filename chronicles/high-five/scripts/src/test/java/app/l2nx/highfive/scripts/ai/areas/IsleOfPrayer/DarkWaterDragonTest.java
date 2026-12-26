/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.IsleOfPrayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DarkWaterDragonTest {
    private static final int DRAGON = 22_267;
    private static final int KINDRED = 18_482;
    private static final int KINDRED_WITH_THE_REWARD = 18_485;
    private static final int WATER_DRAGON_SCALE = 9_691;
    private static final int DOSE = 500;

    private final Death death = mock(Death.class);
    private final Drops drops = mock(Drops.class);
    private final Spawns spawns = mock(Spawns.class);

    @Test
    void dragon_shouldCallFiveShades_atTheFirstBlowAndOnceMoreAtHalfLife() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable dragon = play.npc(DRAGON);
            when(dragon.getMaxHp()).thenReturn(1_000);
            when(dragon.getCurrentHp()).thenReturn(900.0);

            play.attack(player, dragon, false);
            play.attack(player, dragon, false);
            verifySpawned(5, id -> (id == 22_268) || (id == 22_269));

            when(dragon.getCurrentHp()).thenReturn(499.0);
            play.attack(player, dragon, false);
            play.attack(player, dragon, false);
            verifySpawned(10, id -> (id == 22_268) || (id == 22_269));
        }
    }

    @Test
    void kindred_shouldBePoisonedAndHunted_untilItIsRescued() {
        try (ScriptPlay play = play()) {
            final Attackable kindred = play.npc(KINDRED);
            final Npc detractor = play.npc(22_270);
            when(spawns.spawn(anyInt(), any())).thenReturn(detractor);

            play.spawn(kindred);
            verifySpawned(4, id -> (id == 22_270) || (id == 22_271));
            for (int second = 0; second < 119; second++) {
                play.pass(Duration.ofSeconds(1));
            }
            verify(death, times(39)).wound(kindred, DOSE, kindred);
            verifySpawned(12, id -> (id == 22_270) || (id == 22_271));
            verify(spawns, never()).despawn(kindred);

            play.pass(Duration.ofSeconds(1));
            verify(spawns).despawn(kindred);
        }
    }

    @Test
    void savedKindred_shouldRewardWhoHasKilledTheDragon() {
        try (ScriptPlay play = play();
                MockedStatic<World> world = mockStatic(World.class)) {
            final Player killer = player(play, 7);
            final Player mate = player(play, 8);
            joinParty(mate, killer);
            world.when(() -> World.getPlayer(7)).thenReturn(killer);
            world.when(() -> World.getPlayer(8)).thenReturn(mate);
            final Attackable dragon = play.npc(DRAGON);
            play.attack(killer, dragon, false);
            final Attackable kindred = freeTheKindred(play, killer, dragon);

            play.pass(Duration.ofMinutes(2));

            verify(drops).dropAs(kindred, killer, KINDRED_WITH_THE_REWARD);
            verifyNoMoreInteractions(drops);
        }
    }

    @Test
    void savedKindred_shouldRewardThePartyOfTheMomentOfDeath_whenTheKillerLeavesItBeforeTheKillIsTold() {
        try (ScriptPlay play = play();
                MockedStatic<World> world = mockStatic(World.class)) {
            final Player killer = player(play, 7);
            final Player mate = player(play, 9);
            final List<Player> party = joinParty(killer, player(play, 8), mate, player(play, 10));
            final Player stranger = player(play, 5);
            world.when(() -> World.getPlayer(5)).thenReturn(stranger);
            world.when(() -> World.getPlayer(9)).thenReturn(mate);
            final Attackable dragon = play.npc(DRAGON);
            play.attack(stranger, dragon, false);
            play.die(dragon);
            play.attack(killer, dragon, false);
            party.clear();
            when(killer.getParty()).thenReturn(null);
            final Attackable kindred = freeTheKindred(play, killer, dragon);

            play.pass(Duration.ofMinutes(2));

            verify(drops).dropAs(kindred, mate, KINDRED_WITH_THE_REWARD);
            verifyNoMoreInteractions(drops);
            verify(spawns).despawn(kindred);
        }
    }

    @Test
    void savedKindred_shouldGoWithoutAReward_whenTheKillerWasAloneAndHasLeft() {
        try (ScriptPlay play = play();
                MockedStatic<World> _ = mockStatic(World.class)) {
            final Attackable kindred = freeTheKindred(play, player(play, 7), play.npc(DRAGON));

            play.pass(Duration.ofMinutes(2));

            verifyNoInteractions(drops);
            verify(spawns).despawn(kindred);
        }
    }

    @Test
    void rewardOfTheDatapack_shouldBeOneWaterDragonScaleForCertain() throws XPathExpressionException {
        final NodeList items = (NodeList) XPathFactory.newInstance()
                .newXPath()
                .evaluate(
                        "/list/npc[@id=" + KINDRED_WITH_THE_REWARD + "]/dropLists//item",
                        IXmlReader.parseXml(new File("data/stats/npcs/18400-18499.xml")),
                        XPathConstants.NODESET);

        assertThat(IntStream.range(0, items.getLength()).mapToObj(i -> (Element) items.item(i)))
                .extracting(
                        item -> item.getParentNode().getNodeName(),
                        item -> Integer.valueOf(item.getAttribute("id")),
                        item -> Long.valueOf(item.getAttribute("min")),
                        item -> Long.valueOf(item.getAttribute("max")),
                        item -> Double.valueOf(item.getAttribute("chance")))
                .containsExactly(tuple("drop", WATER_DRAGON_SCALE, 1L, 1L, 100.0));
    }

    @Test
    void deadKindred_shouldBringNoReward() {
        try (ScriptPlay play = play()) {
            final Attackable kindred = play.npc(KINDRED);
            final Npc detractor = play.npc(22_270);
            when(spawns.spawn(anyInt(), any())).thenReturn(detractor);
            play.spawn(kindred);
            when(kindred.isDead()).thenReturn(true);

            play.pass(Duration.ofMinutes(2));

            verify(death, never()).wound(any(), anyDouble(), any());
            verify(drops, never()).dropAs(any(), any(), anyInt());
            verify(spawns, never()).despawn(kindred);
        }
    }

    private static Player player(ScriptPlay play, int handle) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        return player;
    }

    private static List<Player> joinParty(Player... players) {
        final List<Player> members = new ArrayList<>(List.of(players));
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(members);
        members.forEach(member -> when(member.getParty()).thenReturn(party));
        return members;
    }

    private Attackable freeTheKindred(ScriptPlay play, Player killer, Attackable dragon) {
        final Attackable kindred = play.npc(KINDRED);
        final Npc detractor = play.npc(22_270);
        when(spawns.spawn(anyInt(), any())).thenReturn(detractor);
        when(spawns.spawn(eq(KINDRED), any())).thenReturn(kindred);
        play.kill(killer, dragon);
        play.spawn(kindred);
        return kindred;
    }

    private void verifySpawned(int count, IntPredicate kinds) {
        verify(spawns, times(count)).spawn(intThat(kinds::test), any());
    }

    private ScriptPlay play() {
        return new ScriptPlay(
                new DarkWaterDragon(death, drops, mock(NpcAi.class), new Parties(), spawns, ScriptPlay.timers()));
    }
}
