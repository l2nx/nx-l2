/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00104_SpiritOfMirrors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00104_SpiritOfMirrorsTest {
    private static final String NAME = "Q00104_SpiritOfMirrors";
    private static final int GALLINT = 30017;
    private static final int ARNOLD = 30041;
    private static final int JOHNSTONE = 30043;
    private static final int KENYOS = 30045;
    private static final int OAK_WAND = 748;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private MockedStatic<Replication> replication;
    private MockedStatic<NewbieGuide> guide;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        guide = mockStatic(NewbieGuide.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00104_SpiritOfMirrors(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 10, 30017-01.htm", "HUMAN, 9, 30017-02.htm", "HUMAN, 10, 30017-03.htm"})
    void gallint_shouldAskHumans_fromLevel10(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, GALLINT);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void guards_shouldAllBeAsked_beforeTheNextStep() {
        play.startQuest(player, NAME, 1);

        play.talk(player, ARNOLD);
        play.talk(player, JOHNSTONE);
        play.talk(player, ARNOLD);
        assertThat(step()).isEqualTo(1);
        play.talk(player, KENYOS);

        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "mage {0}")
    @CsvSource({"false, 0, 1000, 0", "true, 3000, 0, 500"})
    void spirits_shouldBeSealedWithTheWandInHand_andPaidOnce(
            boolean mage, long beginnerShots, long soulshots, long spiritshots) {
        when(player.getRace()).thenReturn(Race.HUMAN);
        when(player.getLevel()).thenReturn(10);
        when(player.isMageClass()).thenReturn(mage);
        play.click(player, GALLINT, "30017-04.htm");
        assertThat(bag.content()).isEqualTo(Map.of(OAK_WAND, 3L));
        play.kill(player, 27003);
        assertThat(bag.content()).isEqualTo(Map.of(OAK_WAND, 3L));
        final Weapon wand = mock(Weapon.class);
        when(wand.getId()).thenReturn(OAK_WAND);
        when(player.getActiveWeaponItem()).thenReturn(wand);

        play.kill(player, 27003);
        play.kill(player, 27003);
        play.kill(player, 27004);
        assertThat(bag.content()).isEqualTo(Map.of(OAK_WAND, 1L, 1135, 1L, 1136, 1L));
        play.talk(player, GALLINT);
        assertThat(lastPage()).isEqualTo("30017-05.html");
        play.kill(player, 27005);
        assertThat(step()).isEqualTo(3);
        play.talk(player, GALLINT);
        play.talk(player, GALLINT);

        assertThat(bag.count(player, 747)).isOne();
        assertThat(bag.count(player, 5790)).isEqualTo(beginnerShots);
        assertThat(bag.count(player, 1835)).isEqualTo(soulshots);
        assertThat(bag.count(player, 2509)).isEqualTo(spiritshots);
        assertThat(bag.count(player, 57)).isEqualTo(16866);
        verify(quests).rewardExperience(player, 39750, 3407);
        verify(player, mage ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_027"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "at step {0}")
    @ValueSource(ints = {2, 3})
    void spirit_shouldBeSealed_alsoAfterTheGuardsWereAsked(int atStep) {
        play.startQuest(player, NAME, atStep);
        bag.with(OAK_WAND, 1).with(1136, 1).with(1137, 1);
        final Weapon wand = mock(Weapon.class);
        when(wand.getId()).thenReturn(OAK_WAND);
        when(player.getActiveWeaponItem()).thenReturn(wand);

        play.kill(player, 27003);

        assertThat(bag.content()).isEqualTo(Map.of(1135, 1L, 1136, 1L, 1137, 1L));
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void spirit_shouldNotBeSealed_withAnotherWeapon() {
        play.startQuest(player, NAME, 1);
        bag.with(OAK_WAND, 3);
        final Weapon sword = mock(Weapon.class);
        when(sword.getId()).thenReturn(1);
        when(player.getActiveWeaponItem()).thenReturn(sword);

        play.kill(player, 27003);

        assertThat(bag.content()).isEqualTo(Map.of(OAK_WAND, 3L));
    }

    @Test
    void gallint_shouldGiveOneWand_toWhoHasNone() {
        play.startQuest(player, NAME, 2);

        play.talk(player, GALLINT);
        play.talk(player, GALLINT);

        assertThat(bag.content()).isEqualTo(Map.of(OAK_WAND, 1L));
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
