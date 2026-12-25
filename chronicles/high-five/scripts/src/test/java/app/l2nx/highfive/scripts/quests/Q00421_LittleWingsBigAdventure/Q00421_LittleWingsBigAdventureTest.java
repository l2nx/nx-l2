/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests.Q00421_LittleWingsBigAdventure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.QuestProgress;
import java.util.UUID;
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

/** The recorder has no hatchling, and nothing is given without one. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class Q00421_LittleWingsBigAdventureTest {
    private static final int LEVEL_OF_THE_HATCHLING = 55;
    private static final int MIMYU = 30747;
    private static final int FLUTE_OF_WIND = 3500;
    private static final int FAIRY_LEAF = 4325;
    /** Of wind, of the star, of twilight and of the abyss. */
    private static final int[] TREES = {27185, 27186, 27187, 27188};

    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
    private final Q00421_LittleWingsBigAdventure quest = mock(Q00421_LittleWingsBigAdventure.class, CALLS_REAL_METHODS);
    private final Player player = items.player(80, 80, 1_000);
    private final QuestProgress progress = QuestProgress.of(player);
    private final Summon hatchling = mock(Summon.class);
    private final Npc npc = mock(Npc.class);

    @BeforeEach
    void setUp() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        items.template(FAIRY_LEAF, "is_stackable", true, "is_questitem", true);
        for (int i = 0; i < 3; i++) {
            items.template(3500 + i);
            items.template(4422 + i);
        }
    }

    @AfterEach
    void close() {
        rateSettings.close();
        items.close();
        skills.close();
        pages.close();
    }

    /** @return the handle of the item */
    private int hold(int itemId, long count) {
        return WorldLoopExtension.callInPass(
                () -> items.hold(player.getInventory(), ItemData.getInstance().getTemplate(itemId), count)
                        .getObjectId());
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private void choose(int flute) {
        final String id = WorldLoopExtension.callInPass(() ->
                player.getInventory().getItemByObjectId(flute).getPersistentId().toString());
        progress.write("fluteId", id);
    }

    private void callTheHatchlingOf(int flute) {
        when(hatchling.getControlObjectId()).thenReturn(flute);
        when(player.getSummon()).thenReturn(hatchling);
        when(player.hasSummon()).thenReturn(true);
    }

    private String talkToMimyu() {
        when(npc.getId()).thenReturn(MIMYU);
        return WorldLoopExtension.callInPass(() -> quest.onTalk(npc, player));
    }

    @Test
    void mimyu_shouldGiveFourLeaves_whenTheHatchlingOfTheFluteIsThere() {
        final int flute = hold(FLUTE_OF_WIND, 1);
        choose(flute);
        callTheHatchlingOf(flute);

        final String page = WorldLoopExtension.callInPass(() -> quest.onEvent("30747-05.html", npc, player));

        assertThat(page).isEqualTo("30747-05.html");
        assertThat(count(FAIRY_LEAF)).isEqualTo(4);
        assertThat(progress.step()).isEqualTo(2);
    }

    /** The same flute has another number then, and its old number may be that of another one. */
    @Test
    void mimyu_shouldKnowTheFluteCronosHasSeen_afterARestart() {
        final QuestState state = player.getQuestState("any");
        when(state.isCreated()).thenReturn(true);
        final int before = hold(FLUTE_OF_WIND, 1);
        final int after = WorldLoopExtension.callInPass(() -> {
            final Item flute = player.getInventory().getItemByObjectId(before);
            flute.setEnchantLevel(LEVEL_OF_THE_HATCHLING);
            assertThat(quest.onEvent("30610-05.htm", npc, player)).isEqualTo("30610-05.htm");

            final UUID id = flute.getPersistentId();
            ItemTransfers.take(ItemProcessType.NONE, player, flute, 1, null);
            items.registry().release(before);
            final Item loaded = new Item(items.registry().handleOf(id), flute.getTemplate());
            player.getInventory().addItem(ItemProcessType.NONE, loaded, null, null);
            return loaded.getObjectId();
        });
        assertThat(after).isNotEqualTo(before);

        callTheHatchlingOf(hold(FLUTE_OF_WIND + 1, 1));
        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent("30747-04.html", npc, player)))
                .isEqualTo("30747-03.html");
        callTheHatchlingOf(after);
        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent("30747-04.html", npc, player)))
                .isEqualTo("30747-04.html");
    }

    /** The number of the flute was written before, which is another one after each restart. */
    @Test
    void mimyu_shouldTakeTheFluteThatIsThere_whenOnlyItsOldNumberIsKnown() {
        progress.set("fluteObjectId", 1);
        callTheHatchlingOf(hold(FLUTE_OF_WIND, 1));
        final int another = hold(FLUTE_OF_WIND + 1, 1);

        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent("30747-04.html", npc, player)))
                .isEqualTo("30747-04.html");
        callTheHatchlingOf(another);
        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent("30747-04.html", npc, player)))
                .isEqualTo("30747-03.html");
    }

    @Test
    void mimyu_shouldGiveNoLeaf_whenAnotherHatchlingIsThere() {
        choose(hold(FLUTE_OF_WIND, 1));
        callTheHatchlingOf(hold(FLUTE_OF_WIND + 1, 1));

        final String page = WorldLoopExtension.callInPass(() -> quest.onEvent("30747-05.html", npc, player));

        assertThat(page).isEqualTo("30747-06.html");
        assertThat(count(FAIRY_LEAF)).isZero();
    }

    /** With a higher rate more leaves come, and those left over go with the last tree. */
    @ParameterizedTest(name = "{0} leaves")
    @ValueSource(ints = {4, 12})
    void trees_shouldEachTakeOneLeafFromTheHatchling(int leaves) {
        final int flute = hold(FLUTE_OF_WIND, 1);
        hold(FAIRY_LEAF, leaves);
        choose(flute);
        progress.set("cond", 2);
        callTheHatchlingOf(flute);

        for (int i = 0; i < TREES.length; i++) {
            when(npc.getId()).thenReturn(TREES[i]);
            for (int blow = 0; blow < 1_000; blow++) {
                WorldLoopExtension.runInPass(() -> quest.onAttack(npc, player, 1, true));
            }
            final boolean last = i == (TREES.length - 1);
            assertThat(count(FAIRY_LEAF)).isEqualTo(last ? 0 : leaves - (i + 1));
        }

        assertThat(progress.memoState()).isEqualTo(15);
        assertThat(progress.step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "flute {0}: bugle {1}")
    @CsvSource({"3500, 4422", "3501, 4423", "3502, 4424"})
    void mimyu_shouldTurnTheFluteIntoItsBugle(int flute, int bugle) {
        choose(hold(flute, 1));
        progress.set("memoState", 16);

        assertThat(talkToMimyu()).isEqualTo("30747-16.html");

        assertThat(count(flute)).isZero();
        assertThat(count(bugle)).isEqualTo(1);
        assertThat(progress.hasEnded()).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"another flute, 30747-18.html", "two flutes, 30747-17.html", "the hatchling still there, 30747-15.html"
    })
    void mimyu_shouldGiveNoBugle_for(String what, String page) {
        final int flute = hold(FLUTE_OF_WIND, 1);
        if (what.equals("another flute")) {
            progress.write("fluteId", UUID.randomUUID().toString());
        } else {
            choose(flute);
        }
        progress.set("memoState", 16);
        if (what.equals("two flutes")) {
            hold(FLUTE_OF_WIND + 1, 1);
        }
        if (what.equals("the hatchling still there")) {
            callTheHatchlingOf(flute);
        }

        assertThat(talkToMimyu()).isEqualTo(page);

        assertThat(count(FLUTE_OF_WIND)).isEqualTo(1);
        assertThat(count(4422)).isZero();
        assertThat(progress.hasEnded()).isFalse();
    }
}
