/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.LoveYourGatekeeper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.message.MessageParam.ItemTemplate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.script.AccountValues;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.events.RunningEvent;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.UUID;
import java.util.function.LongConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LoveYourGatekeeperTest {
    private static final int VOLUNTEER = 32_477;
    private static final int STICK = 12_814;
    private static final int ADENA = 57;
    private static final ItemHolder PRICE = new ItemHolder(ADENA, 10_000);
    private static final CharacterValue AGAIN_AT = CharacterValue.named("LoveYourGatekeeper", "againAt");

    private final Items items = mock(Items.class);
    private final Messages messages = mock(Messages.class);
    private final Casting casting = mock(Casting.class);
    private final AccountValues values = mock(AccountValues.class);
    /** What the store has been asked; it answers a pass later. */
    private final Queue<LongConsumer> asked = new ArrayDeque<>();

    private final UUID account = UUID.randomUUID();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        new AccountStates(
                mock(JdbcAggregateOperations.class),
                mock(AccountPrimePointsRepository.class),
                mock(AccountHardwareRepository.class));
        doAnswer(call -> asked.add(call.getArgument(2))).when(values).findStored(any(), any(), any());
        when(values.latest(any(), any(), anyLong())).thenCallRealMethod();
        when(items.exchange(any(), any(ItemHolder.class), any(ItemHolder.class)))
                .thenReturn(Items.Exchanged.DONE);
        play = new ScriptPlay(
                new LoveYourGatekeeper(RunningEvent.since(Instant.EPOCH), items, messages, casting, values));
        player = character(account);
        when(items.count(player, ADENA)).thenReturn(50_000L);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    private Player character(UUID of) {
        final Player character = play.player();
        when(character.getAccountId()).thenReturn(of);
        WorldLoopExtension.runInPass(
                () -> WorldPartition.loadedGameAccounts().attach(character, of, StoredAccount.NONE));
        return character;
    }

    private void askForAStick() {
        play.click(player, VOLUNTEER, "transform_stick");
    }

    private void answer(long stored) {
        while (!asked.isEmpty()) {
            final LongConsumer answer = asked.remove();
            WorldLoopExtension.runInPass(() -> answer.accept(stored));
        }
    }

    private void assertSticks(int sticks) {
        verify(items, times(sticks))
                .exchange(
                        eq(player),
                        argThat((ItemHolder cost) -> (cost.getId() == ADENA) && (cost.getCount() == 10_000)),
                        argThat((ItemHolder goods) -> (goods.getId() == STICK) && (goods.getCount() == 1)));
    }

    @Test
    void stick_shouldNotBeSold_withoutThePrice() {
        when(items.count(player, ADENA)).thenReturn(PRICE.getCount() - 1);

        askForAStick();

        assertThat(play.pagesOf(player)).containsExactly("32477-3.htm");
        assertThat(asked).isEmpty();
    }

    /** The store answers a pass later, and the player may click again before that. */
    @Test
    void stick_shouldBeSoldOnce_whenThePlayerClicksTwiceBeforeTheAnswer() {
        when(items.count(player, ADENA)).thenReturn(PRICE.getCount());

        askForAStick();
        askForAStick();
        answer(0);

        assertSticks(1);
        verify(messages).showPause(player, new ItemTemplate(STICK), Duration.ofHours(24));
    }

    @Test
    void stick_shouldBeSoldAgain_afterADay() {
        askForAStick();
        answer(0);
        WorldLoopExtension.passAfter(Duration.ofHours(24).minusSeconds(1));
        askForAStick();
        answer(0);
        assertSticks(1);

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        askForAStick();
        answer(0);

        assertSticks(2);
    }

    @Test
    void day_shouldNotBegin_whenTheTradeDidNotHappen() {
        when(items.exchange(any(), any(ItemHolder.class), any(ItemHolder.class)))
                .thenReturn(Items.Exchanged.REFUSED);

        askForAStick();
        answer(0);
        askForAStick();
        answer(0);

        assertSticks(2);
        verifyNoInteractions(messages);
    }

    @Test
    void stick_shouldNotBeSold_toAnotherCharacterOfTheAccountOnTheSameDay() {
        askForAStick();
        answer(inAnHour());

        assertSticks(0);
        verify(messages).showPause(player, new ItemTemplate(STICK), Duration.ofHours(1));
    }

    /** It keeps an offline store: what it has is not stored yet. */
    @Test
    void stick_shouldNotBeSold_whenTheOtherCharacterIsStillInTheWorld() {
        final Player other = character(account);
        WorldLoopExtension.runInPass(() -> AGAIN_AT.set(other, inAnHour()));

        askForAStick();
        answer(0);

        assertSticks(0);
    }

    @Test
    void stick_shouldBeSold_whateverAStrangerHas() {
        final Player stranger = character(UUID.randomUUID());
        WorldLoopExtension.runInPass(() -> AGAIN_AT.set(stranger, inAnHour()));

        askForAStick();
        answer(0);

        assertSticks(1);
    }

    @ParameterizedTest(name = "transformed already: {0}")
    @ValueSource(booleans = {true, false})
    void transform_shouldTurnThePlayerIntoAGatekeeper_outOfNoOtherShape(boolean transformed) {
        try (MockedStatic<Shapes> shapes = mockStatic(Shapes.class)) {
            shapes.when(() -> Shapes.isTransformed(player)).thenReturn(transformed);

            play.click(player, VOLUNTEER, "transform");
        }

        verify(casting, times(transformed ? 0 : 1))
                .castThemselves(eq(player), argThat(skill -> skill.getSkillId() == 5655));
    }

    @Test
    void pages_shouldOpen() {
        play.firstTalk(player, play.npc(VOLUNTEER));
        play.click(player, VOLUNTEER, "32477-5.htm");

        assertThat(play.pagesOf(player)).containsExactly("32477.htm", "32477-5.htm");
    }

    private static long inAnHour() {
        return WorldLoopExtension.<Long>callInPass(ClockBridge::wallMillis)
                + Duration.ofHours(1).toMillis();
    }
}
