/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.mount.Riders;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.Agathions;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.vitality.model.Recommendation;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** What the client of a viewer gets for another player, byte by byte. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerSightTest {
    private static final int CURSED_WEAPON = 8_190;

    /** What stands between the brackets differs by the case; the others take {@link #USUAL}. */
    private static final String CHAR_INFO = "31"
            + "<place>"
            + "<vehicle>"
            + "0100001042006f007400000002000000010000001f000000e8030000e9030000ed030000ef030000f2030000ee030000"
            + "f3030000f4030000ff030000ed030000ea030000eb030000f8030000f7030000f9030000fa030000fb030000fc030000"
            + "fd030000fe03000000040000d0070000d1070000d5070000d7070000da070000d6070000db070000dc070000e7070000"
            + "d5070000d2070000d3070000e0070000df070000e1070000e2070000e3070000e4070000e5070000e6070000e8070000"
            + "040000000100000001000000050000004d010000bc0100000000000078000000500000003c00000028000000"
            + "<flight>"
            + "000000000000f43f000000000000f83f0000000000001e400000000000003840020000000300000001000000"
            + "<title>"
            + "<clan>"
            + "010101"
            + "<dead>"
            + "00010002000800090000"
            + "<effects>"
            + "<medium>"
            + "63002e730f002000000000000000"
            + "<glow>"
            + "02410000000100000000000000000000000000003322110000400000050000000000000066554400"
            + "<cursed>"
            + "4d0000002d0100002e0100000100000020000000";

    private static final Map<String, String> USUAL = Map.ofEntries(
            entry("<place>", "56e9feffdff00300e0f3ffff"),
            entry("<vehicle>", "00000000"),
            entry("<flight>", "00000000000000000000000000000000"),
            entry("<clan>", "3d0000003e0000003f00000040000000"),
            entry("<dead>", "00"),
            entry("<effects>", "10000000"),
            entry("<medium>", "00"),
            entry("<glow>", "00"),
            entry("<cursed>", "00000000"),
            entry("<title>", utf16(" Of the test")));

    /** The handle, the event effects, the mark of a lecture. */
    private static final String EXTRA = "feda00" + "01000010" + "40000000" + "01";

    private static MockedStatic<Vehicle> ships;

    @BeforeEach
    void openStatics() {
        ships = mockStatic(Vehicle.class);
    }

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    static Stream<Arguments> cases() {
        final Consumer<Player> nothing = _ -> {};
        final Consumer<Player> onFoot = player -> when(player.isMounted()).thenReturn(false);
        final Consumer<Player> invisible = player -> when(player.isInvisible()).thenReturn(true);
        final Consumer<Player> dead = player -> when(player.isAlikeDead()).thenReturn(true);
        final Consumer<Player> inOlympiad =
                player -> WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(player, 1, 1, 0));
        final Consumer<Player> aboard = PlayerSightTest::aboard;
        final Consumer<Player> flying = player -> when(player.isFlying()).thenReturn(true);
        final Consumer<Player> cursed =
                player -> WorldLoopExtension.runInPass(() -> CursedHolders.take(player, CURSED_WEAPON));
        return Stream.of(
                arguments("every field", nothing, Map.of()),
                arguments("on foot", onFoot, Map.of("<glow>", "06")),
                arguments("cursed", cursed, Map.of("<clan>", "00".repeat(16), "<cursed>", "07000000")),
                arguments(
                        "on the deck",
                        aboard,
                        Map.of("<place>", "0b000000" + "f4ffffff" + "0d000000", "<vehicle>", "02000020")),
                arguments("dead", dead, Map.of("<dead>", "01")),
                arguments("fallen in the olympiad", dead.andThen(inOlympiad), Map.of()),
                arguments("flying form", flying, Map.of("<flight>", "7800000050000000".repeat(2), "<medium>", "02")),
                arguments("invisible", invisible, Map.of("<title>", utf16("Invisible"), "<effects>", "10001000")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void playerShown_shouldGiveTheClientEveryFieldInItsPlace(
            String name, Consumer<Player> changes, Map<String, String> differs) {
        final CursedWeaponsManager weapons = mock(CursedWeaponsManager.class);
        when(weapons.getLevel(CURSED_WEAPON)).thenReturn(7);
        final Player player = player(changes);

        try (MockedStatic<CursedWeaponsManager> manager = mockStatic(CursedWeaponsManager.class)) {
            manager.when(CursedWeaponsManager::getInstance).thenReturn(weapons);

            assertThat(frames(player)).containsExactly(charInfo(differs), EXTRA);
        }
    }

    private static String charInfo(Map<String, String> differs) {
        String frame = CHAR_INFO;
        for (Map.Entry<String, String> field : USUAL.entrySet()) {
            frame = frame.replace(field.getKey(), differs.getOrDefault(field.getKey(), field.getValue()));
        }
        return frame;
    }

    private static List<String> frames(Player player) {
        final P267Mappers mappers = new P267Mappers(List.of(), List.of(new ReplicationMappers()));
        return WorldLoopExtension.callInPass(() ->
                mappers
                        .serialize(PlayerShown.of(player), mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                        .stream()
                        .map(PlayerSightTest::bytes)
                        .toList());
    }

    private static String utf16(String text) {
        return HexFormat.of().formatHex((text + "\0").getBytes(StandardCharsets.UTF_16LE));
    }

    private static void aboard(Player player) {
        final Vehicle boat = mock(Vehicle.class);
        when(boat.getObjectId()).thenReturn(0x20000002);
        ships.when(() -> Vehicle.isAboard(player)).thenReturn(true);
        ships.when(() -> Vehicle.of(player)).thenReturn(boat);
        ships.when(() -> Vehicle.deckOf(player)).thenReturn(new Location(11, -12, 13));
    }

    /** Every number of it is another one, so that two fields changed for each other show. */
    private static Player player(Consumer<Player> changes) {
        final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        when(player.getObjectId()).thenReturn(0x10000001);
        when(player.getX()).thenReturn(-71_338);
        when(player.getY()).thenReturn(258_271);
        when(player.getZ()).thenReturn(-3_104);
        when(player.getHeading()).thenReturn(16_384);
        when(player.getAppearance().getVisibleName()).thenReturn("Bot");
        when(player.getAppearance().getVisibleTitle()).thenReturn(" Of the test");
        when(player.getAppearance().isFemale()).thenReturn(true);
        when(player.getAppearance().getHairStyle()).thenReturn((byte) 2);
        when(player.getAppearance().getHairColor()).thenReturn((byte) 3);
        when(player.getAppearance().getFace()).thenReturn((byte) 1);
        when(player.getAppearance().getNameColor()).thenReturn(0x112233);
        when(player.getAppearance().getTitleColor()).thenReturn(0x445566);
        when(player.getRace()).thenReturn(Race.DARK_ELF);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setBase(player, PlayerClass.DARK_FIGHTER.getId()));
        when(player.getPlayerClass()).thenReturn(PlayerClass.PALUS_KNIGHT);
        when(player.getInventory().getPaperdollItemDisplayId(anyInt()))
                .thenAnswer(call -> 1_000 + call.<Integer>getArgument(0));
        when(player.getInventory().getPaperdollAugmentationId(anyInt()))
                .thenAnswer(call -> 2_000 + call.<Integer>getArgument(0));
        when(player.getInventory().getTalismanSlots()).thenReturn(4);
        when(player.getInventory().canEquipCloak()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> PvpFlag.set(player, 1));
        WorldLoopExtension.runInPass(() -> Karma.set(player, 5));
        when(player.getMAtkSpd()).thenReturn(333);
        when(player.getPAtkSpd()).thenReturn(444.9);
        when(player.getMovementSpeedMultiplier()).thenReturn(1.25);
        when(player.getRunSpeed()).thenReturn(150.0);
        when(player.getWalkSpeed()).thenReturn(100.0);
        when(player.getSwimRunSpeed()).thenReturn(75.0);
        when(player.getSwimWalkSpeed()).thenReturn(50.0);
        when(player.getAttackSpeedMultiplier()).thenReturn(1.5f);
        when(player.getCollisionRadius()).thenReturn(7.5f);
        when(player.getCollisionHeight()).thenReturn(24.0f);
        final Clan clan = mock(Clan.class);
        when(clan.getReputationScore()).thenReturn(77);
        when(player.getClan()).thenReturn(clan);
        when(player.getClanId()).thenReturn(61);
        when(player.getClanCrestId()).thenReturn(62);
        when(player.getAllyId()).thenReturn(63);
        when(player.getAllyCrestId()).thenReturn(64);
        when(player.getClanCrestLargeId()).thenReturn(65);
        when(player.isRunning()).thenReturn(true);
        when(player.isInCombat()).thenReturn(true);
        when(player.isMounted()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> VisualEffects.start(
                player,
                false,
                AbnormalVisualEffect.DOT_WIND,
                AbnormalVisualEffect.CHANGE_HAIR_P,
                AbnormalVisualEffect.BR_VESPER2));
        when(player.getEnchantEffect()).thenReturn(6);
        WorldLoopExtension.runInPass(() -> Teams.set(player, Team.RED));
        WorldLoopExtension.runInPass(() -> Ranks.keep(player, true, false));
        turn(player, 301);
        WorldLoopExtension.runInPass(() -> Agathions.call(player, 302));
        WorldLoopExtension.runInPass(() -> {
            final Recommendation recommendation = new Recommendation();
            recommendation.setReceived(99);
            Recommendation.KEY.attach(player, recommendation);
            Riders.onAStrider(player, 12_526, 0);
            Cubics.setLimit(player, 2);
            Cubics.summon(player, cubic(9));
            Cubics.summon(player, cubic(8));
        });
        changes.accept(player);
        return player;
    }

    private static Cubic cubic(int id) {
        final Cubic cubic = mock(Cubic.class);
        when(cubic.getId()).thenReturn(id);
        return cubic;
    }

    private static String bytes(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }

    private static void turn(Player player, int displayId) {
        final Transform transform = mock(Transform.class);
        when(transform.getDisplayId()).thenReturn(displayId);
        WorldLoopExtension.runInPass(() -> Shapes.set(player, transform));
    }
}
