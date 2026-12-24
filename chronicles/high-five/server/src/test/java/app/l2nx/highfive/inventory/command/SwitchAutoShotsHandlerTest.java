/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.autoshot.view.AutoShotsSwitched;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.PrivateStores;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SwitchAutoShotsHandlerTest {
    private static final int SHOT_ID = 1463;

    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private final Item shots = mock(Item.class);
    private final EtcItem template = mock(EtcItem.class);
    private final Weapon weapon = mock(Weapon.class);

    @BeforeEach
    void setUp() {
        when(player.getInventory()).thenReturn(inventory);
        when(player.getActiveWeaponItem()).thenReturn(weapon);
        when(weapon.getCrystalTypePlus()).thenReturn(CrystalType.D);
        when(inventory.getItemByItemId(SHOT_ID)).thenReturn(shots);
        when(inventory.canManipulateWithItemId(SHOT_ID)).thenReturn(true);
        when(shots.getId()).thenReturn(SHOT_ID);
        when(shots.getCount()).thenReturn(10L);
        when(shots.getTemplate()).thenReturn(template);
        when(template.getCrystalType()).thenReturn(CrystalType.D);
    }

    @AfterEach
    void releaseStatics() {
        stores.close();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(names = {"SOULSHOT", "SPIRITSHOT"})
    void handle_shouldTurnTheShotsOn_andChargeTheWeapon(ActionType kind) {
        turnOn(kind);

        assertThat(areOn()).isTrue();
        verify(player).tell(new AutoShotsSwitched(SHOT_ID, true));
        verify(player).rechargeShots(true, true);
    }

    @Test
    void handle_shouldTellAboutTheGrade_andStillTurnTheShotsOn() {
        when(template.getCrystalType()).thenReturn(CrystalType.C);

        turnOn(ActionType.SPIRITSHOT);

        verify(player).tell(MessageKey.YOUR_SPIRITSHOT_DOES_NOT_MATCH_THE_WEAPON_S_GRADE);
        verify(player).tell(new AutoShotsSwitched(SHOT_ID, true));
    }

    @Test
    void handle_shouldChargeTheSummon_whenThereIsEnoughForAHit() {
        final Summon summon = mock(Summon.class);
        when(summon.getSoulShotsPerHit()).thenReturn((short) 10);
        when(player.hasSummon()).thenReturn(true);
        when(player.getSummon()).thenReturn(summon);

        turnOn(ActionType.SUMMON_SOULSHOT);

        verify(summon).rechargeShots(true, true);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(names = {"SUMMON_SOULSHOT", "SUMMON_SPIRITSHOT", "FISHINGSHOT", "NONE"})
    void handle_shouldNotTurnOnWhatThePlayerCannotUseByItself(ActionType kind) {
        turnOn(kind);

        assertThat(areOn()).isFalse();
    }

    @ParameterizedTest(name = "in use: {0}")
    @ValueSource(booleans = {true, false})
    void handle_shouldTurnTheShotsOff_andTellItOnce(boolean inUse) {
        when(template.getDefaultAction()).thenReturn(ActionType.SOULSHOT);
        if (inUse) {
            WorldLoopExtension.runInPass(() -> AutoShots.turnOn(player, SHOT_ID));
        }

        switchShots(false);

        assertThat(areOn()).isFalse();
        verify(player).tell(new AutoShotsSwitched(SHOT_ID, false));
        verify(player)
                .tell(MessageShown.builder(MessageKey.THE_AUTOMATIC_USE_OF_S1_HAS_BEEN_DEACTIVATED)
                        .item(SHOT_ID)
                        .build());
    }

    private boolean areOn() {
        return WorldLoopExtension.callInPass(() -> AutoShots.isOn(player, SHOT_ID));
    }

    private void turnOn(ActionType kind) {
        when(template.getDefaultAction()).thenReturn(kind);
        switchShots(true);
    }

    private void switchShots(boolean active) {
        WorldLoopExtension.runInPass(
                () -> new SwitchAutoShotsHandler().handle(player, new SwitchAutoShots(SHOT_ID, active)));
    }
}
