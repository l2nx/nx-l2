/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.COUPLE")
@ResourceLock(WorldLoopExtension.LOCK)
class WeddingsTest {
    private final HeldItems items = new HeldItems();
    private final ChangedSetting<CoupleSettings> settings = ChangedSetting.of(GameSettings.COUPLE, "price=500");
    private final Couple couple = mock(Couple.class);
    private final CoupleManager couples = mock(CoupleManager.class);
    private final MockedStatic<CoupleManager> manager = mockStatic(CoupleManager.class);
    private final Player bride = player();
    private final Player groom = player();
    /** Of each marriage, whether the price was taken in the same move. */
    private final List<Boolean> marriages = new ArrayList<>();

    private Player player() {
        final Player player = mock(Player.class);
        items.giveBag(player, 80, 20, 1_000);
        return player;
    }

    @BeforeEach
    void engage() {
        manager.when(CoupleManager::getInstance).thenReturn(couples);
        when(couples.getCouple(anyLong())).thenReturn(couple);
        doAnswer(_ -> marriages.add(WorldPartition.writeBehind().isMoving()))
                .when(couples)
                .marry(couple);
        WorldLoopExtension.runInPass(() -> {
            Couples.engage(bride, couple);
            Couples.engage(groom, couple);
        });
    }

    @AfterEach
    void tearDown() {
        manager.close();
        settings.close();
        items.close();
    }

    @Test
    void hold_shouldMarryThem_inTheMoveThatTakesThePriceOfBoth() {
        hold(500, 700);

        assertThat(wedding()).isTrue();

        assertThat(marriages).containsExactly(true);
        assertThat(adenaLeft()).containsExactly(0L, 200L);
    }

    @Test
    void hold_shouldTakeNothingFromEither_whenOneCannotPay() {
        hold(500, 499);

        assertThat(wedding()).isFalse();

        verify(couples, never()).marry(any());
        assertThat(adenaLeft()).containsExactly(500L, 499L);
    }

    @Test
    void hold_shouldMarryThem_whenTheWeddingCostsNothing() {
        settings.to("price=0");

        assertThat(wedding()).isTrue();

        assertThat(marriages).hasSize(1);
    }

    private boolean wedding() {
        return WorldLoopExtension.<Boolean>callInPass(() -> new Weddings().hold(bride, groom));
    }

    private void hold(long ofTheBride, long ofTheGroom) {
        final EtcItem adena = items.adena();
        WorldLoopExtension.runInPass(() -> {
            items.hold(bride.getInventory(), adena, ofTheBride);
            items.hold(groom.getInventory(), adena, ofTheGroom);
        });
    }

    private List<Long> adenaLeft() {
        return WorldLoopExtension.callInPass(() ->
                List.of(bride.getInventory().getAdena(), groom.getInventory().getAdena()));
    }
}
