/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterAction;
import app.l2nx.highfive.character.CoupleGestures;
import app.l2nx.highfive.character.Gestures;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.trade.StoreWindows;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UseActionHandlerTest {
    private static final int SIT = 0;
    private static final int WALK_OR_RUN = 1;
    private static final int BOW = 26;

    private final Player player = mock(Player.class);
    private final EffectList effects = mock(EffectList.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final MockedStatic<Seats> seats = mockStatic(Seats.class);
    private final MockedStatic<FakeDeaths> deaths = mockStatic(FakeDeaths.class);
    private final MockedStatic<Gestures> gestures = mockStatic(Gestures.class);
    private final MockedStatic<CoupleGestures> couples = mockStatic(CoupleGestures.class);
    private final MockedStatic<StoreWindows> stores = mockStatic(StoreWindows.class);

    @BeforeEach
    void setUp() {
        final GameClient client = mock(GameClient.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.GESTURE)).thenReturn(true);
        when(limits.admits(PacketLimit.INVENTORY)).thenReturn(true);
        when(player.getEffectList()).thenReturn(effects);
    }

    @AfterEach
    void tearDown() {
        List.of(seats, deaths, gestures, couples, stores).forEach(MockedStatic::close);
    }

    private void use(int number) {
        WorldLoopExtension.runInPass(() -> new UseActionHandler().handle(player, new UseAction(number)));
    }

    /** Each of these windows comes with the whole bag or a recipe book. */
    @ParameterizedTest
    @EnumSource(names = {"SELL", "SELL_AS_A_WHOLE", "BUY", "DWARVEN_WORKSHOP", "COMMON_WORKSHOP"})
    void handle_shouldOpenNoWindow_whenThePlayerAsksTooFast(CharacterAction action) {
        when(limits.admits(PacketLimit.INVENTORY)).thenReturn(false);

        use(action.getNumber());

        stores.verifyNoInteractions();
        verify(player).tell(ServerText.DOING_THAT_TOO_FAST);
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void handle_shouldSitOrStand() {
        use(SIT);

        seats.verify(() -> Seats.sitOrStand(player));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void handle_shouldChangeTheWalk(boolean running) {
        when(player.isRunning()).thenReturn(running);

        use(WALK_OR_RUN);

        verify(player, running ? times(1) : never()).setWalking();
        verify(player, running ? never() : times(1)).setRunning();
    }

    @ParameterizedTest
    @CsvSource({
        "12, 2", "13, 3", "14, 4", "24, 6", "25, 5", "26, 7", "29, 8", "30, 9", "31, 10", "33, 11", "34, 12", "35, 13",
        "62, 14", "66, 15"
    })
    void handle_shouldMakeTheGestureOfTheNumber(int number, int gesture) {
        use(number);

        gestures.verify(() -> Gestures.make(player, gesture));
    }

    @ParameterizedTest
    @CsvSource({"71, 16", "72, 17", "73, 18"})
    void handle_shouldAskThePartner(int number, int gesture) {
        use(number);

        couples.verify(() -> CoupleGestures.ask(player, gesture));
    }

    @Test
    void handle_shouldOpenTheEditorsOfTheStores() {
        use(10);
        use(61);
        use(28);

        stores.verify(() -> StoreWindows.editSellList(player, false));
        stores.verify(() -> StoreWindows.editSellList(player, true));
        stores.verify(() -> StoreWindows.editBuyList(player));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 16, -1, 1_000})
    void handle_shouldFreeTheClient_whenTheActionIsNotHere(int number) {
        use(number);

        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void handle_shouldLetAFeigningPlayerOnlyGetUp() {
        deaths.when(() -> FakeDeaths.isLying(player)).thenReturn(true);

        use(BOW);
        use(SIT);

        verify(player).tell(ActionCancelled.INSTANCE);
        gestures.verifyNoInteractions();
        seats.verifyNoInteractions();
        deaths.verify(() -> FakeDeaths.getUp(player));
    }

    @Test
    void handle_shouldLetATransformedPlayerOnlyWalkAndRun() {
        WorldLoopExtension.runInPass(() -> Shapes.set(player, mock(Transform.class)));

        use(BOW);
        use(WALK_OR_RUN);

        verify(player).tell(ActionCancelled.INSTANCE);
        gestures.verifyNoInteractions();
        verify(player).setRunning();
    }

    @Test
    void handle_shouldObeyThePenaltyOfAReportedPlayer() {
        final AbstractEffect effect = mock(AbstractEffect.class);
        when(effect.checkCondition(any())).thenReturn(true);
        when(effect.checkCondition(BOW)).thenReturn(false);
        final BuffInfo penalty = mock(BuffInfo.class);
        when(penalty.getEffects()).thenReturn(List.of(effect));
        when(effects.getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY)).thenReturn(penalty);

        use(BOW);
        use(SIT);

        verify(player).tell(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
        gestures.verifyNoInteractions();
        seats.verify(() -> Seats.sitOrStand(player));
    }
}
