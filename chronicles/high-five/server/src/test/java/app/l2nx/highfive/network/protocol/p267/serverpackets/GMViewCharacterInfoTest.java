/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyByte;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.view.CharacterInspected;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.ProgressView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.network.codec.PacketWriter;
import java.util.stream.IntStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GMViewCharacterInfoTest {
    /** Every slot of the window holds its own number of the inventory, above the given one. */
    private static String worn(int above) {
        return IntStream.of(ServerPacket.paperdollOrder())
                .mapToObj(slot -> "%08x".formatted(Integer.reverseBytes(above + slot)))
                .collect(joining());
    }

    @ParameterizedTest
    @CsvSource({"2, 0200", ", feff"})
    void writeImpl_shouldWriteTheFieldsInTheOrderOfTheClient(Byte element, String elementBytes) {
        final PlaceView place = mock(PlaceView.class);
        when(place.x()).thenReturn(101);
        when(place.y()).thenReturn(102);
        when(place.z()).thenReturn(103);
        when(place.heading()).thenReturn(104);
        final VitalsView vitals = mock(VitalsView.class);
        when(vitals.maxHp()).thenReturn(113);
        when(vitals.hp()).thenReturn(114.6);
        when(vitals.maxMp()).thenReturn(115);
        when(vitals.mp()).thenReturn(116.6);
        when(vitals.maxCp()).thenReturn(143);
        when(vitals.cp()).thenReturn(144.6);
        final SpeedView speed = mock(SpeedView.class);
        when(speed.attackSpeed()).thenReturn(123);
        when(speed.castSpeed()).thenReturn(129);
        when(speed.run()).thenReturn(133.4);
        when(speed.walk()).thenReturn(134.4);
        when(speed.swimRun()).thenReturn(135.4);
        when(speed.swimWalk()).thenReturn(136.4);
        when(speed.flying()).thenReturn(true);
        when(speed.movementMultiplier()).thenReturn(1.5);
        when(speed.attackMultiplier()).thenReturn(1.25);
        when(speed.running()).thenReturn(true);
        final IdentityView identity = mock(IdentityView.class);
        when(identity.level()).thenReturn(105);
        when(identity.gameMaster()).thenReturn(true);
        final LooksView looks = mock(LooksView.class);
        when(looks.collisionRadius()).thenReturn(8.0);
        when(looks.collisionHeight()).thenReturn(23.5);
        when(looks.hairStyle()).thenReturn(2);
        when(looks.hairColor()).thenReturn(3);
        when(looks.face()).thenReturn(1);
        when(looks.mountType()).thenReturn(MountType.WYVERN);
        when(looks.nameColor()).thenReturn(146);
        when(looks.titleColor()).thenReturn(147);
        final EquipmentView equipment = mock(EquipmentView.class);
        when(equipment.talismanSlots()).thenReturn(121);
        when(equipment.cloakSlot()).thenReturn(true);
        final StandingView standing = mock(StandingView.class);
        when(standing.pvpFlag()).thenReturn(131);
        when(standing.karma()).thenReturn(132);
        when(standing.recommendations()).thenReturn(142);
        when(standing.noblesse()).thenReturn(true);
        final ClanView clan = mock(ClanView.class);
        when(clan.clanId()).thenReturn(137);
        when(clan.crestId()).thenReturn(138);
        when(clan.allianceId()).thenReturn(139);
        when(clan.pledgeClass()).thenReturn(145);
        final CombatStatsView stats = mock(CombatStatsView.class);
        when(stats.strength()).thenReturn(107);
        when(stats.dexterity()).thenReturn(108);
        when(stats.constitution()).thenReturn(109);
        when(stats.intelligence()).thenReturn(110);
        when(stats.wit()).thenReturn(111);
        when(stats.mentality()).thenReturn(112);
        when(stats.physicalAttack()).thenReturn(122.6);
        when(stats.physicalDefence()).thenReturn(124.6);
        when(stats.evasion()).thenReturn(125);
        when(stats.accuracy()).thenReturn(126);
        when(stats.criticalRate()).thenReturn(127);
        when(stats.magicAttack()).thenReturn(128.6);
        when(stats.magicDefence()).thenReturn(130.6);
        when(stats.attackElement()).thenReturn(element);
        when(stats.attackElementPower()).thenReturn(148);
        final ProgressView progress = mock(ProgressView.class);
        when(progress.exp()).thenReturn(106L);
        when(progress.levelShare()).thenReturn(0.5);
        when(progress.sp()).thenReturn(117L);
        when(progress.load()).thenReturn(118);
        when(progress.maxLoad()).thenReturn(119);
        when(progress.pkKills()).thenReturn(120);
        when(progress.crafts()).thenReturn(true);
        when(progress.pvpKills()).thenReturn(140);
        when(progress.recommendationsLeft()).thenReturn(141);
        when(progress.fame()).thenReturn(149);
        when(progress.vitality()).thenReturn(150);
        when(identity.race()).thenReturn(Race.ELF);
        when(identity.sex()).thenReturn(Sex.FEMALE);
        when(identity.playerClass()).thenReturn(PlayerClass.DUELIST);
        when(equipment.itemHandle(anyInt())).thenAnswer(call -> 1_000 + call.<Integer>getArgument(0));
        when(equipment.itemId(anyInt())).thenAnswer(call -> 2_000 + call.<Integer>getArgument(0));
        when(equipment.augmentation(anyInt())).thenAnswer(call -> 3_000 + call.<Integer>getArgument(0));
        when(stats.elementDefence(anyByte())).thenAnswer(call -> 10 + call.<Byte>getArgument(0));
        final OwnStateShown state = OwnStateShown.builder()
                .handle(7)
                .place(place)
                .vitals(vitals)
                .speed(speed)
                .identity(identity)
                .looks(looks)
                .equipment(equipment)
                .standing(standing)
                .clan(clan)
                .combatStats(stats)
                .progress(progress)
                .build();

        final CharacterInspected event = new CharacterInspected("Al", "Lord", true, PrivateStoreType.SELL, state);

        assertThat(written(out -> new GMViewCharacterInfo(event).writeImpl(null, new PacketWriter(out))))
                .isEqualTo("95" + "650000006600000067000000680000000700000041006c0000000100000001000000"
                        + "58000000690000006a00000000000000000000000000e03f6b0000006c000000"
                        + "6d0000006e0000006f0000007000000071000000720000007300000074000000"
                        + "75000000760000007700000078000000" + worn(1_000) + worn(2_000) + worn(3_000)
                        + "79000000010000007a0000007b0000007c0000007d0000007e0000007f000000"
                        + "80000000810000007b0000008200000083000000840000008500000086000000"
                        + "870000008800000085000000860000008500000086000000000000000000f83f"
                        + "000000000000f43f000000000000204000000000008037400200000003000000"
                        + "01000000010000004c006f00720064000000890000008a0000008b000000020101"
                        + "780000008c0000008d008e0058000000000000008f00000090000000014191000000"
                        + "010192000000" + "93000000" + elementBytes + "94000a000b000c000d000e000f009500000096000000");
    }
}
