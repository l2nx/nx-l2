/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.MasterOfEnchanting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MasterOfEnchantingTest {
    private static final int YOGI = 32599;
    private static final int STAFF = 13539;
    private static final int SCROLL = 13540;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final WorldMail mail = mock(WorldMail.class);
    private final List<Consumer<Boolean>> askedMail = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final Events events = mock(Events.class);
        final EventRegistration event = mock(EventRegistration.class);
        when(events.define(any())).thenAnswer(call -> {
            final ScriptRegistration on = call.getArgument(0);
            when(event.npc(YOGI)).thenAnswer(_ -> on.npc(YOGI));
            return event;
        });
        when(event.begin()).thenReturn(Instant.EPOCH.plusSeconds(1));
        doAnswer(call -> askedMail.add(call.getArgument(2))).when(mail).hasAttached(any(), any(), any());
        play = new ScriptPlay(new MasterOfEnchanting(events, bag, mail, mock(Messages.class)));
        player = play.player();
        final Calendar created = Calendar.getInstance();
        created.setTimeInMillis(0);
        when(player.getCreateDate()).thenReturn(created);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void scrolls_shouldCostTheirPrice() {
        bag.with(ADENA, 5_000_001);

        play.click(player, YOGI, "buy_scroll_10");

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 1L, SCROLL, 10L));
        assertThat(play.pagesOf(player)).containsExactly("32599-scroll-ok.htm");
    }

    @Test
    void scrolls_shouldNotBeSold_toAPlayerWithoutTheAdena() {
        bag.with(ADENA, 499_999);

        play.click(player, YOGI, "buy_scroll_1");

        assertThat(bag.content()).containsOnlyKeys(ADENA);
        assertThat(play.pagesOf(player)).containsExactly("32599-s1-no.htm");
    }

    @Test
    void staff_shouldBeSoldOnce_whenTwoClicksWaitForTheMail() {
        bag.with(ADENA, 10_000_000);

        play.click(player, YOGI, "buy_staff");
        play.click(player, YOGI, "buy_staff");
        WorldLoopExtension.runInPass(() -> askedMail.forEach(answer -> answer.accept(false)));

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 9_000_000L, STAFF, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32599-staffbuyed.htm", "32599-staffcant.htm");
    }

    @Test
    void staff_shouldNotBeSold_whileOneWaitsInTheMail() {
        bag.with(ADENA, 10_000_000);

        play.click(player, YOGI, "buy_staff");
        WorldLoopExtension.runInPass(() -> askedMail.getFirst().accept(true));

        assertThat(bag.content()).containsOnlyKeys(ADENA);
    }

    @ParameterizedTest(name = "+{0}")
    @CsvSource({
        "4, 6406 1",
        "5, 6406 2 6407 1",
        "6, 6406 3 6407 2",
        "8, 955 1",
        "9, 955 1 956 1",
        "10, 951 1",
        "11, 951 1 952 1",
        "12, 948 1",
        "13, 729 1",
        "15, 13992 1",
        "16, 8762 1",
        "17, 959 1",
        "18, 13991 1",
        "19, 13990 1",
        "22, 13989 1",
        "23, 13988 1",
        "24, 13988 1"
    })
    void reward_shouldBelongToTheEnchantment(int enchantment, String expected) {
        wear(enchantment);

        play.click(player, YOGI, "receive_reward");

        final String[] parts = expected.split(" ");
        assertThat(bag.content()).hasSize(parts.length / 2);
        for (int i = 0; i < parts.length; i += 2) {
            assertThat(bag.content()).containsEntry(Integer.parseInt(parts[i]), Long.parseLong(parts[i + 1]));
        }
    }

    @ParameterizedTest(name = "+{0}")
    @CsvSource({"7, 13074 13075 13076, 1", "14, 13518 13519 13522, 1", "20, 9570 9571 9572, 1", "21, 9570 9571 9572, 3"
    })
    void reward_shouldHoldOneOfTheChoice(int enchantment, String choice, int kinds) {
        wear(enchantment);

        play.click(player, YOGI, "receive_reward");

        assertThat(bag.content()).hasSize(kinds);
        assertThat(bag.content().keySet().stream().filter(item -> choice.contains(item.toString())))
                .hasSize(1);
    }

    @Test
    void reward_shouldNotBeGiven_forAStaffBelowFour() {
        wear(3);

        play.click(player, YOGI, "receive_reward");

        assertThat(bag.content()).containsOnlyKeys(STAFF);
        assertThat(play.pagesOf(player)).containsExactly("32599-rewardnostaff.htm");
    }

    private void wear(int enchantment) {
        final Item staff = mock(Item.class);
        when(staff.getId()).thenReturn(STAFF);
        when(staff.getEnchantLevel()).thenReturn(enchantment);
        when(player.getActiveWeaponInstance()).thenReturn(staff);
        bag.with(STAFF, 1);
    }
}
