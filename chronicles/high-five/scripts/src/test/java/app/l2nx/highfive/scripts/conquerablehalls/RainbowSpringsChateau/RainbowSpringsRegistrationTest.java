/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls.RainbowSpringsChateau;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.siege.clanhalls.RegistrationRows;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** A clan pays all the War Decrees of its leader for a place in the game. */
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.CLAN_HALL_SIEGE")
class RainbowSpringsRegistrationTest {
    private static final int MESSENGER = 35_604;
    private static final int WAR_DECREE = 8_034;
    private static final long DECREES = 50;
    private static final int CLAN = 1;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final SiegableHall hall = mock(SiegableHall.class);
    private final Clan clan = mock(Clan.class);
    private final Items items = mock(Items.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private MockedStatic<Items> payments;
    private ClanHallSiege<?> siege;
    private ScriptPlay play;
    private Player leader;

    @BeforeEach
    void leadAClanToTheMessenger() {
        final CHSiegeManager sieges = mock(CHSiegeManager.class);
        final ClanTable clans = mock(ClanTable.class);
        bind(CHSiegeManager.class, CHSiegeManager::getInstance, sieges);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        payments = mockStatic(Items.class);
        bridges.add(payments);
        when(sieges.getSiegableHall(ClanHallSiege.RAINBOW_SPRINGS)).thenReturn(hall);
        when(sieges.registrationRows(ClanHallSiege.RAINBOW_SPRINGS))
                .thenReturn(RegistrationRows.builder().build());
        when(clans.getClan(CLAN)).thenReturn(clan);
        when(hall.getId()).thenReturn(ClanHallSiege.RAINBOW_SPRINGS);
        when(hall.getPersistentId()).thenReturn(UUID.randomUUID());
        when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
        when(hall.getNextSiegeTime())
                .thenAnswer(_ -> ClockBridge.wallMillis() + Duration.ofDays(14).toMillis());
        when(hall.isRegistering()).thenReturn(true);
        doAnswer(call -> siege = call.getArgument(0)).when(hall).setSiege(any());
        when(clan.getId()).thenReturn(CLAN);
        when(clan.getLevel()).thenReturn(5);
        when(clan.getMembersCount()).thenReturn(5);

        play = new ScriptPlay(new RainbowSpringsChateau(
                new HallSieges(sieges), mock(Spawns.class), mock(Speech.class), ScriptPlay.timers(), items));
        play.start();
        leader = play.player();
        when(leader.getClan()).thenReturn(clan);
        when(leader.isClanLeader()).thenReturn(true);
        when(items.count(leader, WAR_DECREE)).thenReturn(DECREES);
        payments.when(() -> Items.charge(ItemProcessType.DESTROY, leader, WAR_DECREE, DECREES, leader))
                .thenReturn(true);
    }

    @AfterEach
    void close() {
        play.close();
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private boolean isRegistered() {
        return WorldLoopExtension.callInPass(() -> siege.checkIsAttacker(clan));
    }

    @Test
    void register_shouldTakeTheWarDecrees_andEnlistTheClan() {
        play.click(leader, MESSENGER, "Register");

        payments.verify(() -> Items.charge(ItemProcessType.DESTROY, leader, WAR_DECREE, DECREES, leader));
        assertThat(play.pagesOf(leader)).containsExactly("35604-06.htm");
        assertThat(isRegistered()).isTrue();
    }

    /** Also when the date has passed already: the clan is still being dissolved. */
    @Test
    void register_shouldRefuseAClanThatIsBeingDissolved_beforeItPays() {
        when(clan.getDissolvingExpiryTime()).thenReturn(1L);

        play.click(leader, MESSENGER, "Register");

        verify(leader)
                .tell(
                        MessageKey
                                .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION);
        assertThat(play.pagesOf(leader)).isEmpty();
        payments.verify(() -> Items.charge(any(), any(), anyInt(), anyLong(), any()), never());
        assertThat(isRegistered()).isFalse();
    }

    @Test
    void cancel_shouldSendForTheLeader_whenAnotherMemberAsks() {
        when(leader.isClanLeader()).thenReturn(false);

        play.click(leader, MESSENGER, "Cancel");

        assertThat(play.pagesOf(leader)).containsExactly("35604-07.htm");
    }
}
