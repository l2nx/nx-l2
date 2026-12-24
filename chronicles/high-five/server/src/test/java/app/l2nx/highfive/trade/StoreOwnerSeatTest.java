/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.movement.SitAnimation;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import java.lang.reflect.Field;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** Who sits is paralysed and uses no item, so an owner without a store must not be left sitting. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StoreOwnerSeatTest {
    private static final Duration ONE_SECOND = Duration.ofSeconds(1);
    private static final Duration SEATED = Duration.ofSeconds(3);
    private static final Duration BOTH_WAYS = Duration.ofSeconds(6);

    private final Player owner = mock(Player.class, CALLS_REAL_METHODS);

    private final MockedStatic<Replication> replication = mockStatic(Replication.class);

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        // A mock runs no initializers.
        set(Creature.class, "template", mock(CreatureTemplate.class));
        set(Creature.class, "effectList", mock(EffectList.class));
        set(WorldObject.class, "location", new Location(0, 0, 0));
        doReturn(false).when(owner).isInOfflineMode();
        doReturn(false).when(owner).isCastingNow();
        doReturn(false).when(owner).isAttackDisabled();
        doReturn(false).when(owner).isOutOfControl();
        doReturn(false).when(owner).isImmobilized();
        doReturn(false).when(owner).isAlikeDead();
        doNothing().when(owner).breakAttack();
        doNothing().when(owner).broadcastUserInfo();
        doReturn(mock(PlayerAI.class)).when(owner).getAI();
    }

    @AfterEach
    void tearDown() {
        replication.close();
    }

    private void set(Class<?> declaring, String name, Object value) throws ReflectiveOperationException {
        final Field field = declaring.getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    private void opensAStore() {
        WorldLoopExtension.runInPass(() -> {
            Postures.sitDown(owner);
            PrivateStores.open(owner, PrivateStoreType.SELL);
        });
    }

    private void closesTheStore() {
        WorldLoopExtension.runInPass(() -> PrivateStores.close(owner));
    }

    @Test
    void owner_shouldLookStanding_asSoonAsTheyBeginToStandUp() {
        opensAStore();
        WorldLoopExtension.passAfter(SEATED);
        assertThat(WorldLoopExtension.callInPass(() -> SitAnimation.looksSeated(owner)))
                .isTrue();
        closesTheStore();

        assertThat(WorldLoopExtension.callInPass(() -> SitAnimation.looksSeated(owner)))
                .isFalse();
    }

    // The stand is asked for, but refused as long as the window of the next store is open.
    @Test
    void owner_shouldLookSeated_whenTheyFillTheNextListFromTheirSeat() {
        opensAStore();
        closesTheStore();
        WorldLoopExtension.runInPass(() -> PrivateStores.open(owner, PrivateStoreType.SELL_MANAGE));
        assertThat(WorldLoopExtension.callInPass(() -> SitAnimation.looksSeated(owner)))
                .isTrue();
        WorldLoopExtension.passAfter(SEATED);

        assertThat(WorldLoopExtension.callInPass(() -> SitAnimation.looksSeated(owner)))
                .isTrue();
        assertSits(true);
    }

    private void assertSits(boolean sits) {
        assertThat(WorldLoopExtension.callInPass(() -> Seats.isSitting(owner))).isEqualTo(sits);
        assertThat(WorldLoopExtension.callInPass(owner::isParalyzed)).isEqualTo(sits);
    }

    @Test
    void owner_shouldStand_whenTheStoreClosesWhileTheySitDown() {
        opensAStore();
        WorldLoopExtension.passAfter(ONE_SECOND);
        closesTheStore();
        WorldLoopExtension.passAfter(SEATED);
        WorldLoopExtension.passAfter(SEATED);

        assertSits(false);
    }

    @Test
    void owner_shouldStand_whenEverythingIsSold() {
        opensAStore();
        WorldLoopExtension.passAfter(SEATED);
        WorldLoopExtension.runInPass(() -> StoreDeals.closeIfEmpty(owner, StoreLists.sellListOf(owner)));
        WorldLoopExtension.passAfter(SEATED);

        assertSits(false);
    }

    @Test
    void owner_shouldSitAgain_whenTheNextStoreOpensWhileTheyStandUp() {
        opensAStore();
        WorldLoopExtension.passAfter(SEATED);
        closesTheStore();
        WorldLoopExtension.passAfter(ONE_SECOND);
        opensAStore();
        WorldLoopExtension.passAfter(SEATED);
        WorldLoopExtension.passAfter(SEATED);

        assertSits(true);
    }

    @Test
    void owner_shouldStand_whenTheyComeBackToLife_andHaveDiedWhileTheySatDown() {
        setField(owner, "vitals", new Vitals());
        doNothing().when(owner).updateEffectIcons();
        doReturn(mock(ClientPort.class)).when(owner).getPort();
        doReturn(false).when(owner).isInsideZone(any());
        opensAStore();
        doReturn(true).when(owner).isAlikeDead();
        closesTheStore();
        WorldLoopExtension.passAfter(SEATED);
        assertSits(true);

        doReturn(false).when(owner).isAlikeDead();
        try (MockedStatic<DecayTaskManager> decay = mockStatic(DecayTaskManager.class);
                MockedStatic<StatusIconsShown> icons = mockStatic(StatusIconsShown.class)) {
            decay.when(DecayTaskManager::getInstance).thenReturn(mock(DecayTaskManager.class));
            WorldLoopExtension.runInPass(() -> owner.doRevive());
        }
        WorldLoopExtension.passAfter(SEATED);

        assertSits(false);
    }

    // The store would move with them.
    @Test
    void owner_shouldSit_whenTheyAskToStandWithTheNextStoreAlreadyOpen() {
        opensAStore();
        WorldLoopExtension.passAfter(SEATED);
        closesTheStore();
        opensAStore();
        WorldLoopExtension.runInPass(() -> Postures.standUp(owner));
        WorldLoopExtension.passAfter(SEATED);
        WorldLoopExtension.passAfter(SEATED);

        assertSits(true);
    }

    @Test
    void owner_shouldKeepTheSeat_whenNobodyPlaysTheCharacter() {
        opensAStore();
        WorldLoopExtension.passAfter(SEATED);
        doReturn(true).when(owner).isInOfflineMode();
        closesTheStore();
        WorldLoopExtension.passAfter(BOTH_WAYS);

        assertSits(true);
    }

    @Test
    void player_shouldStand_whenTheyAskForItWhileTheySitDown() {
        WorldLoopExtension.runInPass(() -> Postures.sitDown(owner));
        WorldLoopExtension.passAfter(ONE_SECOND);
        WorldLoopExtension.runInPass(() -> Postures.standUp(owner));
        WorldLoopExtension.passAfter(SEATED);
        WorldLoopExtension.passAfter(SEATED);

        assertSits(false);
    }

    @Test
    void player_shouldKeepTheSeat_whenTheyChangeTheirMindTwice() {
        WorldLoopExtension.runInPass(() -> Postures.sitDown(owner));
        WorldLoopExtension.runInPass(() -> Postures.standUp(owner));
        WorldLoopExtension.runInPass(() -> Postures.sitDown(owner));
        WorldLoopExtension.passAfter(SEATED);
        WorldLoopExtension.passAfter(SEATED);

        assertSits(true);
    }
}
