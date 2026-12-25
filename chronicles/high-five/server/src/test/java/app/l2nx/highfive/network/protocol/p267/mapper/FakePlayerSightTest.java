/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.actor.holders.npc.FakePlayerHolder;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FakePlayerSightTest {
    @Test
    void fakePlayer_shouldBeDrawnWithTheLooksOfItsTemplate() {
        assertThat(shown())
                .isEqualTo(
                        "3156e9feffdff00300e0f3ffff000000000100001042006f007400000002000000010000002000000000000000e90300"
                                + "00ea030000eb030000ec030000ed030000ee030000ef030000f0030000ea030000f1030000f203000000000000000000"
                                + "000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
                                + "000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
                                + "0000000000000000000000000000000000000000000100000001000000050000004d010000bc01000000000000780000"
                                + "00500000003c0000002800000000000000000000000000000000000000000000000000f43f000000000000f83f000000"
                                + "0000001e4000000000000038400200000003000000010000004f00660020007400680065002000740065007300740000"
                                + "003d0000003e0000003f00000040000000000101000000010000001000000000630040420f0020000000000000000602"
                                + "410000000101010b0000000c0000000d0000003322110000400000040000000000000066554400000000000000000000"
                                + "0000002e0100000100000020000000");
    }

    private static String shown() {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(61);
        when(clan.getCrestId()).thenReturn(62);
        when(clan.getAllyId()).thenReturn(63);
        when(clan.getAllyCrestId()).thenReturn(64);
        when(clan.getCrestLargeId()).thenReturn(65);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(61)).thenReturn(clan);
        final Npc npc = npc();
        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            final List<ByteBuf> frames =
                    WorldLoopExtension.callInPass(() -> new P267Mappers(List.of(), List.of(new ReplicationMappers()))
                            .serialize(PlayerShown.of(npc), mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT));
            try {
                return ByteBufUtil.hexDump(
                        frames.getFirst(), 2, frames.getFirst().readableBytes() - 2);
            } finally {
                frames.forEach(ByteBuf::release);
            }
        }
    }

    private static Npc npc() {
        final FakePlayerHolder data = new FakePlayerHolder(new StatSet(Map.ofEntries(
                Map.entry("classId", 32),
                Map.entry("hair", 2),
                Map.entry("hairColor", 3),
                Map.entry("face", 1),
                Map.entry("nameColor", 0x112233),
                Map.entry("titleColor", 0x445566),
                Map.entry("equipHead", 1_001),
                Map.entry("equipRHand", 1_002),
                Map.entry("equipLHand", 1_003),
                Map.entry("equipGloves", 1_004),
                Map.entry("equipChest", 1_005),
                Map.entry("equipLegs", 1_006),
                Map.entry("equipFeet", 1_007),
                Map.entry("equipCloak", 1_008),
                Map.entry("equipHair", 1_009),
                Map.entry("equipHair2", 1_010),
                Map.entry("agathionId", 302),
                Map.entry("weaponEnchantLevel", 6),
                Map.entry("fishing", true),
                Map.entry("baitLocationX", 11),
                Map.entry("baitLocationY", 12),
                Map.entry("baitLocationZ", 13),
                Map.entry("recommends", 99),
                Map.entry("nobleLevel", 1),
                Map.entry("hero", true),
                Map.entry("clanId", 61),
                Map.entry("pledgeStatus", 4),
                Map.entry("sitting", true),
                Map.entry("privateStoreType", 1))));
        final Npc npc = mock(Npc.class, RETURNS_DEEP_STUBS);
        when(npc.getTemplate().getFakePlayerInfo()).thenReturn(data);
        when(npc.getTemplate().getSex()).thenReturn(Sex.FEMALE);
        when(npc.getTemplate().getTitle()).thenReturn("Of the test");
        when(npc.getName()).thenReturn("Bot");
        when(npc.getRace()).thenReturn(Race.DARK_ELF);
        WorldLoopExtension.runInPass(() -> Teams.set(npc, Team.RED));
        when(npc.getObjectId()).thenReturn(0x10000001);
        when(npc.getX()).thenReturn(-71_338);
        when(npc.getY()).thenReturn(258_271);
        when(npc.getZ()).thenReturn(-3_104);
        when(npc.getHeading()).thenReturn(16_384);
        when(npc.getScriptValue()).thenReturn(1);
        WorldLoopExtension.runInPass(() -> Karma.set(npc, 5));
        when(npc.getMAtkSpd()).thenReturn(333);
        when(npc.getPAtkSpd()).thenReturn(444.9);
        when(npc.getMovementSpeedMultiplier()).thenReturn(1.25);
        when(npc.getRunSpeed()).thenReturn(150.0);
        when(npc.getWalkSpeed()).thenReturn(100.0);
        when(npc.getSwimRunSpeed()).thenReturn(75.0);
        when(npc.getSwimWalkSpeed()).thenReturn(50.0);
        when(npc.getAttackSpeedMultiplier()).thenReturn(1.5f);
        when(npc.getCollisionRadius()).thenReturn(7.5);
        when(npc.getCollisionHeight()).thenReturn(24.0);
        when(npc.isRunning()).thenReturn(true);
        when(npc.isInCombat()).thenReturn(true);
        WorldLoopExtension.runInPass(() ->
                VisualEffects.start(npc, false, AbnormalVisualEffect.DOT_WIND, AbnormalVisualEffect.CHANGE_HAIR_P));
        return npc;
    }
}
