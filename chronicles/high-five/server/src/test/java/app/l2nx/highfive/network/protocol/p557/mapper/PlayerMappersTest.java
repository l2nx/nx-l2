/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.world.combat.Relation;
import app.l2nx.highfive.world.combat.Relations;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.HealthView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.PlayerActivityView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.protocol.game.p557.wire.SExCharInfo;
import app.l2nx.protocol.game.p557.wire.SRelationChanged;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PlayerMappersTest {
    private static final int HANDLE = 0x10000001;

    private final PlaceView place = mock(PlaceView.class);
    private final HealthView health = mock(HealthView.class);
    private final SpeedView speed = mock(SpeedView.class);
    private final IdentityView identity = mock(IdentityView.class);
    private final LooksView looks = mock(LooksView.class);
    private final EquipmentView equipment = mock(EquipmentView.class);
    private final StandingView standing = mock(StandingView.class);
    private final ClanView clan = mock(ClanView.class);
    private final PlayerActivityView activity = mock(PlayerActivityView.class);

    @BeforeEach
    void setUp() {
        // A mock answers a wrapper type with 0, where a view without a value answers null.
        when(place.vehicle()).thenReturn(null);
        when(looks.transformationId()).thenReturn(null);
        when(looks.agathionId()).thenReturn(null);
        when(looks.mountNpcId()).thenReturn(null);
        when(standing.cursedWeaponLevel()).thenReturn(null);
        when(looks.name()).thenReturn("Alice");
        when(looks.title()).thenReturn("Hi");
        when(looks.mountType()).thenReturn(MountType.NONE);
        when(looks.team()).thenReturn(Team.NONE);
        when(looks.cubicIds()).thenReturn(new int[] {3});
        when(identity.race()).thenReturn(Race.ELF);
        when(identity.sex()).thenReturn(Sex.FEMALE);
        when(identity.playerClass()).thenReturn(PlayerClass.TEMPLE_KNIGHT);
        when(identity.baseClass()).thenReturn(PlayerClass.TEMPLE_KNIGHT);
        when(clan.clanId()).thenReturn(5);
        when(activity.privateStore()).thenReturn(PrivateStoreType.NONE);
    }

    private SExCharInfo packet(boolean invisible) {
        final PlayerShown event = PlayerShown.builder()
                .handle(HANDLE)
                .place(place)
                .health(health)
                .speed(speed)
                .identity(identity)
                .looks(looks)
                .equipment(equipment)
                .standing(standing)
                .clan(clan)
                .activity(activity)
                .invisible(invisible)
                .build();
        return (SExCharInfo) Rows.packet(new PlayerMappers().rows(), event);
    }

    @Test
    void player_shouldBeWhoItIs() {
        when(standing.karma()).thenReturn(240);

        final SExCharInfo actual = packet(false);

        assertThat(actual.objectId()).isEqualTo(HANDLE);
        assertThat(actual.name()).isEqualTo("Alice");
        assertThat(actual.title()).isEqualTo("Hi");
        assertThat(actual.baseClassId())
                .isEqualTo(PlayerClass.TEMPLE_KNIGHT.getRootClass().getId());
        assertThat(actual.classId()).isEqualTo(PlayerClass.TEMPLE_KNIGHT.getId());
        assertThat(actual.classLevel()).isEqualTo(2);
        assertThat(actual.reputation()).isEqualTo(-240);
        assertThat(actual.clanId()).isEqualTo(5);
        assertThat(actual.standing()).isTrue();
        assertThat(actual.cubicIds()).containsExactly(3);
    }

    @Test
    void equipment_shouldShowAWeaponAsBothHands_withItsLifeStone() {
        when(equipment.isWorn(Inventory.PAPERDOLL_RHAND)).thenReturn(true);
        when(equipment.itemId(Inventory.PAPERDOLL_RHAND)).thenReturn(6_580);
        when(equipment.augmentation(Inventory.PAPERDOLL_RHAND)).thenReturn((12 << 16) | 11);

        final SExCharInfo actual = packet(false);

        assertThat(actual.wornItemIds()).containsExactly(0, 0, 6_580, 0, 0, 0, 0, 0, 0, 6_580, 0, 0);
        assertThat(actual.augmentations().getFirst()).isEqualTo(new SExCharInfo.Augmentation(11, 12));
        assertThat(actual.augmentations().getLast()).isEqualTo(SExCharInfo.Augmentation.NONE);
    }

    @Test
    void player_shouldHideItsClan_withACursedWeapon() {
        when(standing.cursedWeaponLevel()).thenReturn(4);

        final SExCharInfo actual = packet(false);

        assertThat(actual.clanId()).isZero();
        assertThat(actual.cursedWeaponLevel()).isEqualTo(4);
    }

    @Test
    void player_shouldTellAGameMaster_thatNobodyElseSeesIt() {
        final SExCharInfo actual = packet(true);

        assertThat(actual.title()).isEqualTo("Invisible");
        assertThat(actual.visualEffectIds()).containsExactly(21);
    }

    @Test
    void player_shouldShowWhatItRidesAndWhereItFishes() {
        when(looks.mountNpcId()).thenReturn(12_526);
        when(activity.bait()).thenReturn(new Location(1, -2, 3));

        final SExCharInfo actual = packet(false);

        assertThat(actual.mountNpcId()).isEqualTo(1_012_526);
        assertThat(actual.fishing()).isTrue();
        assertThat(actual.baitY()).isEqualTo(-2);
    }

    @ParameterizedTest
    @CsvSource({"SELL, 1", "BUY, 3", "PACKAGE_SELL, 8", "SELL_BUFFS, 0"})
    void store_shouldBeOneTheClientKnows(PrivateStoreType store, int expected) {
        when(activity.privateStore()).thenReturn(store);

        assertThat(packet(false).privateStoreType()).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "CLAN_MEMBER, 0x40",
        "SIEGE_ENEMY, 0x1000",
        "ONE_SIDED_WAR, 0x2000",
        "MUTUAL_WAR, 0x6000",
        "ALLIANCE_MEMBER, 0x10000",
        "TERRITORY_WAR, 0x80000"
    })
    void relation_shouldHaveTheBitOfTheClient(Relation relation, int bit) {
        assertThat(relation(new Relations(1 << relation.ordinal())))
                .isEqualTo(SRelationChanged.builder()
                        .objectId(HANDLE)
                        .relation(bit)
                        .attackable(true)
                        .reputation(-240)
                        .pvpFlag(1)
                        .build());
    }

    @ParameterizedTest
    @CsvSource({"0, 0x30", "1, 0x28", "2, 0x27", "8, 0x21"})
    void relation_shouldTellThePlaceInACommonParty(int place, int bits) {
        final Relations relations = mock(Relations.class);
        when(relations.partyPlace()).thenReturn(place);

        assertThat(relation(relations).relation()).isEqualTo(bits);
    }

    private static SRelationChanged relation(Relations relations) {
        return (SRelationChanged) Rows.packet(
                new PlayerMappers().rows(),
                RelationShown.builder()
                        .handle(HANDLE)
                        .relations(relations)
                        .attackable(true)
                        .karma(240)
                        .pvpFlag(1)
                        .build(),
                null);
    }
}
