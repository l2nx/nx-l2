/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.network.protocol.Rows;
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
import app.l2nx.protocol.game.p557.serverpackets.SExUserInfoInvenweight;
import app.l2nx.protocol.game.p557.wire.SExUserInfoAbnormalVisualEffect;
import app.l2nx.protocol.game.p557.wire.SExUserInfoCubic;
import app.l2nx.protocol.game.p557.wire.SExUserInfoEquipSlot;
import app.l2nx.protocol.game.p557.wire.SUserInfo;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OwnStateMappingTest {
    private static final int HANDLE = 0x10000001;

    private final PlaceView place = mock(PlaceView.class);
    private final VitalsView vitals = mock(VitalsView.class);
    private final SpeedView speed = mock(SpeedView.class);
    private final IdentityView identity = mock(IdentityView.class);
    private final LooksView looks = mock(LooksView.class);
    private final EquipmentView equipment = mock(EquipmentView.class);
    private final StandingView standing = mock(StandingView.class);
    private final ClanView clan = mock(ClanView.class);
    private final CombatStatsView combatStats = mock(CombatStatsView.class);
    private final ProgressView progress = mock(ProgressView.class);

    @BeforeEach
    void setUp() {
        // A mock answers a wrapper type with 0, where a view without a value answers null.
        when(place.vehicle()).thenReturn(null);
        when(looks.transformationId()).thenReturn(null);
        when(looks.agathionId()).thenReturn(null);
        when(standing.cursedWeaponLevel()).thenReturn(null);
        when(combatStats.attackElement()).thenReturn(null);
        when(looks.name()).thenReturn("Alice");
        when(looks.mountType()).thenReturn(MountType.NONE);
        when(looks.team()).thenReturn(Team.NONE);
        when(looks.cubicIds()).thenReturn(new int[] {3});
        when(identity.race()).thenReturn(Race.ELF);
        when(identity.sex()).thenReturn(Sex.FEMALE);
        when(identity.playerClass()).thenReturn(PlayerClass.TEMPLE_KNIGHT);
        when(identity.baseClass()).thenReturn(PlayerClass.TEMPLE_KNIGHT);
    }

    @Test
    void ownState_shouldBeTheFivePacketsOfOneCharacter() {
        assertThat(packets(false))
                .hasExactlyElementsOfTypes(
                        SUserInfo.class,
                        SExUserInfoInvenweight.class,
                        SExUserInfoEquipSlot.class,
                        SExUserInfoCubic.class,
                        SExUserInfoAbnormalVisualEffect.class);
    }

    @Test
    void userInfo_shouldRoundAsTheClientShowsIt_andTurnKarmaIntoNegativeReputation() {
        when(vitals.hp()).thenReturn(150.6);
        when(vitals.maxHp()).thenReturn(300);
        when(speed.run()).thenReturn(119.6);
        when(standing.karma()).thenReturn(240);

        final SUserInfo info = userInfo();

        assertThat(info.points().hp()).isEqualTo(151);
        assertThat(info.speeds().run()).isEqualTo(120);
        assertThat(info.speeds().flyRun()).isZero();
        assertThat(info.social().reputation()).isEqualTo(-240);
        assertThat(info.identity().rootClassId())
                .isEqualTo(PlayerClass.TEMPLE_KNIGHT.getRootClass().getId());
    }

    @ParameterizedTest
    @CsvSource({"ATTACKER, 0x1C0", "DEFENDER, 0xC0", "TERRITORY_ATTACKER, 0x1040"})
    void relation_shouldShowTheClanLeaderAndItsSideOfTheSiege(StandingView.SiegeSide side, int relation) {
        when(clan.leader()).thenReturn(true);
        when(standing.siegeSide()).thenReturn(side);

        assertThat(userInfo().relation()).isEqualTo(relation);
    }

    @ParameterizedTest
    @CsvSource({
        "false, false, NONE, 0, 0",
        "true, false, NONE, 1, 0",
        "false, true, NONE, 2, 120",
        "false, true, WYVERN, 0, 120",
        "true, true, WYVERN, 1, 120"
    })
    void flight_shouldTellAFlyingFormFromARiderOfAWyvern(
            boolean inWater, boolean flying, MountType mount, int shown, int flyRun) {
        when(speed.run()).thenReturn(120.0);
        when(speed.inWater()).thenReturn(inWater);
        when(speed.flying()).thenReturn(flying);
        when(looks.mountType()).thenReturn(mount);

        final SUserInfo info = userInfo();

        assertThat(info.place().waterOrFlight()).isEqualTo(shown);
        assertThat(info.speeds().flyRun()).isEqualTo(flyRun);
    }

    @Test
    void title_shouldTellAGameMasterThatNobodySeesIt() {
        when(looks.title()).thenReturn("Hi");
        when(identity.gameMaster()).thenReturn(true);

        assertThat(((SUserInfo) packets(true).getFirst()).clan().title()).isEqualTo("[Invisible]");
        assertThat(userInfo().clan().title()).isEqualTo("Hi");
    }

    @Test
    void equipment_shouldTellEmptySlotsToo_soThatATakenOffItemGoes() {
        when(equipment.augmentation(Inventory.PAPERDOLL_GLOVES)).thenReturn(null);
        when(equipment.isWorn(Inventory.PAPERDOLL_CHEST)).thenReturn(true);
        when(equipment.itemHandle(Inventory.PAPERDOLL_CHEST)).thenReturn(6);
        when(equipment.itemId(Inventory.PAPERDOLL_CHEST)).thenReturn(7);
        when(equipment.augmentation(Inventory.PAPERDOLL_CHEST)).thenReturn((9 << 16) | 8);

        final SExUserInfoEquipSlot packet =
                (SExUserInfoEquipSlot) packets(false).get(2);

        assertThat(packet.slots()).hasSize(P557Paperdoll.SLOTS.size());
        assertThat(packet.slots().get(9))
                .isEqualTo(SExUserInfoEquipSlot.Slot.builder().slot(9).build());
        assertThat(packet.slots().get(10))
                .isEqualTo(SExUserInfoEquipSlot.Slot.builder()
                        .slot(10)
                        .itemObjectId(6)
                        .itemId(7)
                        .augmentationOption1(8)
                        .augmentationOption2(9)
                        .build());
    }

    @Test
    void effects_shouldDrawAnInvisibleCharacterAsHidden() {
        assertThat(packets(true).getLast()).isEqualTo(new SExUserInfoAbnormalVisualEffect(HANDLE, 0, List.of(21)));
    }

    private SUserInfo userInfo() {
        return (SUserInfo) packets(false).getFirst();
    }

    private List<?> packets(boolean invisible) {
        return (List<?>) Rows.packet(
                new CharacterMappers().rows(),
                OwnStateShown.builder()
                        .handle(HANDLE)
                        .place(place)
                        .vitals(vitals)
                        .speed(speed)
                        .identity(identity)
                        .looks(looks)
                        .equipment(equipment)
                        .standing(standing)
                        .clan(clan)
                        .combatStats(combatStats)
                        .progress(progress)
                        .invisible(invisible)
                        .build());
    }
}
