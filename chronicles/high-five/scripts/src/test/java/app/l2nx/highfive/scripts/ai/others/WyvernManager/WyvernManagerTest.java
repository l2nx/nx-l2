/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.WyvernManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** The siege: the rest is in the record of the script. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WyvernManagerTest {
    private static final int MANAGER_OF_GLUDIO = 35101;
    private static final int MANAGER_OF_SHANTY = 36457;
    private static final int WIND_STRIDER = 12526;
    private static final int WYVERN = 12621;
    private static final int CRYSTAL_B_GRADE = 1460;
    private static final int CLAN = 7;

    private final boolean always = FeatureConfig.ALLOW_WYVERN_ALWAYS;
    private final boolean duringSiege = FeatureConfig.ALLOW_WYVERN_DURING_SIEGE;
    private final Items items = mock(Items.class);
    private final SiegeZone besieged = mock(SiegeZone.class);
    private MockedStatic<Mounts> mounts;
    private ScriptPlay play;
    private Player lord;

    @BeforeEach
    void aLordOnAStriderDuringASiege() {
        FeatureConfig.ALLOW_WYVERN_ALWAYS = false;
        FeatureConfig.ALLOW_WYVERN_DURING_SIEGE = false;
        play = new ScriptPlay(new WyvernManager(items, mock(SevenSigns.class)));
        lord = play.player();
        when(lord.isClanLeader()).thenReturn(true);
        when(lord.getClanId()).thenReturn(CLAN);
        when(besieged.isActive()).thenReturn(true);
        when(items.count(lord, CRYSTAL_B_GRADE)).thenReturn(25L);
        mounts = mockStatic(Mounts.class);
        mounts.when(() -> Mounts.npcIdOf(lord)).thenReturn(WIND_STRIDER);
        mounts.when(() -> Mounts.levelOf(lord)).thenReturn(55);
        mounts.when(() -> Mounts.typeOf(lord)).thenReturn(MountType.STRIDER);
        mounts.when(() -> Mounts.mount(lord, WYVERN, true)).thenReturn(true);
    }

    @AfterEach
    void close() {
        mounts.close();
        play.close();
        FeatureConfig.ALLOW_WYVERN_ALWAYS = always;
        FeatureConfig.ALLOW_WYVERN_DURING_SIEGE = duringSiege;
    }

    @Test
    void lordOfTheCastle_shouldGetAWyvern_duringItsSiege() {
        final Npc manager = managerOfACastleOf(CLAN);

        play.click(lord, manager, "RideWyvern");

        mounts.verify(() -> Mounts.mount(lord, WYVERN, true));
        verify(items).take(lord, CRYSTAL_B_GRADE, 25);
        assertThat(play.pagesOf(lord)).containsExactly("wyvernmanager-04.html");
    }

    @Test
    void lord_shouldNotPay_whenTheWyvernCannotBeMounted() {
        final Npc manager = managerOfACastleOf(CLAN);
        mounts.when(() -> Mounts.mount(lord, WYVERN, true)).thenReturn(false);

        play.click(lord, manager, "RideWyvern");

        verify(items, never()).take(any(), anyInt(), anyLong());
        assertThat(play.pagesOf(lord)).isEmpty();
    }

    @Test
    void lordOfAnotherClan_shouldBeRefused_duringTheSiegeOfTheCastle() {
        final Npc manager = managerOfACastleOf(CLAN + 1);

        play.click(lord, manager, "RideWyvern");

        assertRefused();
    }

    @Test
    void lordOfTheFortress_shouldBeRefused_duringItsSiege_alsoWithTheNearestCastle() {
        final Npc manager = play.npc(MANAGER_OF_SHANTY);
        final Clan owner = mock(Clan.class);
        when(owner.getId()).thenReturn(CLAN);
        final Fort fort = mock(Fort.class);
        when(fort.getOwnerClan()).thenReturn(owner);
        when(fort.getZone()).thenReturn(besieged);
        when(manager.getFort()).thenReturn(fort);
        final Castle nearest = castleOf(CLAN);
        when(manager.getCastle()).thenReturn(nearest);

        play.click(lord, manager, "RideWyvern");

        assertRefused();
    }

    private void assertRefused() {
        verify(lord).tell(ScriptText.WYVERN_NOT_IN_SIEGE);
        verify(items, never()).take(any(), anyInt(), anyLong());
        assertThat(play.pagesOf(lord)).isEmpty();
    }

    private Npc managerOfACastleOf(int clan) {
        final Npc manager = play.npc(MANAGER_OF_GLUDIO);
        final Castle castle = castleOf(clan);
        when(manager.getCastle()).thenReturn(castle);
        return manager;
    }

    private Castle castleOf(int clan) {
        final Castle castle = mock(Castle.class);
        when(castle.getOwnerId()).thenReturn(clan);
        when(castle.getZone()).thenReturn(besieged);
        return castle;
    }
}
