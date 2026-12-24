/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00235_MimirsElixir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00235_MimirsElixirTest {
    private static final String NAME = "Q00235_MimirsElixir";
    private static final int LADD = 30721;
    private static final int URN = 31149;
    private static final int BLOODY_GUARDIAN = 21090;
    private static final int STAR_OF_DESTINY = 5011;
    private static final int MIXING_STONE = 5905;
    private static final int BLOOD_FIRE = 6318;
    private static final int ELIXIR = 6319;
    private static final int PURE_SILVER = 6320;
    private static final int TRUE_GOLD = 6321;
    private static final int ENCHANT_WEAPON_A = 729;
    private static final int FIND_BLOOD_FIRE = 6;
    private static final int MIX_THE_ELIXIR = 7;
    private static final int DRINK_THE_ELIXIR = 8;

    private final Bag bag = new Bag();
    private final Casting casting = mock(Casting.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        play = new ScriptPlay(new Q00235_MimirsElixir(new Quests(), bag, casting));
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "step {0}, the monster {1}")
    @CsvSource({"3, 21090", "6, 20965"})
    void kill_shouldGiveNothing_whenTheMonsterBelongsToTheOtherHunt(int step, int monster) {
        play.startQuest(player, NAME, step);

        play.kill(player, monster);

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }

    @Test
    void kill_shouldMoveOn_whoHasBoughtTheBloodFire() {
        bag.with(BLOOD_FIRE, 1);
        play.startQuest(player, NAME, FIND_BLOOD_FIRE);

        play.kill(player, BLOODY_GUARDIAN);

        assertThat(bag.content()).isEqualTo(Map.of(BLOOD_FIRE, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(MIX_THE_ELIXIR);
    }

    @Test
    void urn_shouldMixOneElixir() {
        bag.with(BLOOD_FIRE, 1).with(PURE_SILVER, 1).with(TRUE_GOLD, 1);
        play.startQuest(player, NAME, MIX_THE_ELIXIR);

        play.click(player, URN, "31149-11.html");
        play.click(player, URN, "31149-11.html");

        assertThat(play.pagesOf(player)).containsExactly("31149-11.html");
        assertThat(bag.content()).isEqualTo(Map.of(ELIXIR, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(DRINK_THE_ELIXIR);
    }

    @Test
    void urn_shouldTakeNothing_whenAnIngredientIsMissing() {
        bag.with(BLOOD_FIRE, 1).with(PURE_SILVER, 1);
        play.startQuest(player, NAME, MIX_THE_ELIXIR);

        play.click(player, URN, "31149-11.html");

        assertThat(play.pagesOf(player)).containsExactly("31149-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(BLOOD_FIRE, 1L, PURE_SILVER, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(MIX_THE_ELIXIR);
    }

    @Test
    void ladd_shouldRewardOnce() {
        bag.with(STAR_OF_DESTINY, 1).with(MIXING_STONE, 1).with(ELIXIR, 1);
        play.startQuest(player, NAME, DRINK_THE_ELIXIR);

        play.click(player, LADD, "30721-19.html");
        play.click(player, LADD, "30721-19.html");

        assertThat(play.pagesOf(player)).containsExactly("30721-19.html");
        assertThat(bag.content()).containsEntry(ENCHANT_WEAPON_A, 1L).doesNotContainKey(STAR_OF_DESTINY);
        verify(casting).cast(any(), eq(player), any());
    }
}
