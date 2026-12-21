/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.highfive.character.DeleteFailure;
import app.l2nx.highfive.character.view.CharacterCreateFailed;
import app.l2nx.highfive.character.view.CharacterCreated;
import app.l2nx.highfive.character.view.CharacterDeleteFailed;
import app.l2nx.highfive.character.view.CharacterDeleted;
import app.l2nx.highfive.character.view.CharacterListShown;
import app.l2nx.highfive.character.view.CharacterNameChecked;
import app.l2nx.highfive.character.view.CharacterSelected;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.character.view.RestartAnswered;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.character.view.StartingClassesShown;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.login.view.Authenticated;
import app.l2nx.highfive.login.view.AuthenticationFailed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.game.p557.wire.SCharacterSelected;
import app.l2nx.protocol.game.p557.wire.SCharacterSelectionInfo;
import app.l2nx.protocol.game.p557.wire.SNewCharacterSuccess;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class CharacterMappersTest {
    private static final P557Mappers MAPPERS = new P557Mappers(List.of(
            new ActionCancelledMapper(),
            new AuthenticatedMapper(),
            new AuthenticationFailedMapper(),
            new CharacterCreatedMapper(),
            new CharacterCreateFailedMapper(),
            new CharacterDeletedMapper(),
            new CharacterDeleteFailedMapper(),
            new CharacterNameCheckedMapper(),
            new HtmlDialogShownMapper(),
            new RestartAnsweredMapper(),
            new ServerClosedMapper(),
            new WorldLeftMapper()));

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("fixedPackets")
    void serialize_shouldWriteTheAnswerOfTheEvent(ViewEvent event, String expected) {
        final ByteBuf frame = MAPPERS.serialize(event, null, UnpooledByteBufAllocator.DEFAULT);
        try {
            assertThat(ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2)).isEqualTo(expected);
        } finally {
            frame.release();
        }
    }

    static Stream<Arguments> fixedPackets() {
        return Stream.of(
                Arguments.of(Authenticated.INSTANCE, "0affffffff00000000"),
                Arguments.of(AuthenticationFailed.INSTANCE, "0a0000000001000000"),
                Arguments.of(ActionCancelled.INSTANCE, "1f00000000"),
                Arguments.of(CharacterCreated.INSTANCE, "0f01000000"),
                Arguments.of(new CharacterCreateFailed(CreateFailure.CREATION_FAILED), "1000000000"),
                Arguments.of(new CharacterCreateFailed(CreateFailure.TOO_MANY_CHARACTERS), "1001000000"),
                Arguments.of(new CharacterCreateFailed(CreateFailure.NAME_ALREADY_EXISTS), "1002000000"),
                Arguments.of(new CharacterCreateFailed(CreateFailure.NAME_TOO_LONG), "1003000000"),
                Arguments.of(new CharacterCreateFailed(CreateFailure.INCORRECT_NAME), "1004000000"),
                Arguments.of(new CharacterNameChecked(null), "fe0e01ffffffff"),
                Arguments.of(new CharacterNameChecked(CreateFailure.NAME_ALREADY_EXISTS), "fe0e0102000000"),
                Arguments.of(CharacterDeleted.INSTANCE, "1d"),
                Arguments.of(new CharacterDeleteFailed(DeleteFailure.LOADED), "1e01000000"),
                Arguments.of(new CharacterDeleteFailed(DeleteFailure.SECONDARY_PASSWORD_MISSING), "1e01000000"),
                Arguments.of(new CharacterDeleteFailed(DeleteFailure.CLAN_MEMBER), "1e02000000"),
                Arguments.of(new CharacterDeleteFailed(DeleteFailure.CLAN_LEADER), "1e03000000"),
                Arguments.of(RestartAnswered.ACCEPTED, "7101000000"),
                Arguments.of(RestartAnswered.REFUSED, "7100000000"),
                Arguments.of(ServerClosed.INSTANCE, "20"),
                Arguments.of(WorldLeft.INSTANCE, "84"),
                Arguments.of(
                        HtmlDialogShown.builder()
                                .scope(HtmlActionScope.NPC_HTML)
                                .npcHandle(5)
                                .html("no")
                                .build(),
                        "19050000006e006f000000000000000000000000"));
    }

    @Test
    void list_shouldPutEveryWornItemInTheClientsSlotAndDeriveTheWireValues() {
        final ExperienceData experience = mock(ExperienceData.class);
        when(experience.getExpForLevel(20)).thenReturn(10_000L);
        when(experience.getExpForLevel(21)).thenReturn(14_000L);
        final CharacterListShown event = CharacterListShown.builder()
                .login("alice")
                .playOk1(7)
                .characters(List.of(summary()))
                .activeSlot(0)
                .build();

        final SCharacterSelectionInfo actual =
                (SCharacterSelectionInfo) new CharacterListShownMapper(experience).map(event, null);

        final SCharacterSelectionInfo.Slot slot = actual.slots().getFirst();
        // Item ids are 100 + the High Five slot; under, ear, weapon twice (one and two hands), talismans and belt.
        assertThat(slot.paperdollItemIds().subList(0, 19))
                .containsExactly(
                        100, 108, 109, 104, 113, 114, 101, 105, 107, 110, 106, 111, 112, 123, 105, 102, 103, 116, 115);
        assertThat(slot.paperdollItemIds().subList(19, 24)).containsOnly(0);
        assertThat(slot.paperdollItemIds().subList(24, 31)).containsExactly(117, 118, 119, 120, 121, 122, 124);
        assertThat(slot.paperdollItemIds().subList(31, 60)).containsOnly(0);
        assertThat(slot.enchants()).containsExactly(6, 11, 1, 10, 12);
        assertThat(slot.weaponEnchant()).isEqualTo(127);
        assertThat(slot.augmentationOption1()).isEqualTo(0x1234);
        assertThat(slot.augmentationOption2()).isEqualTo(0x5678);
        assertThat(slot.reputation()).isEqualTo(-240);
        assertThat(slot.expPercent()).isEqualTo(0.25);
        assertThat(slot.deleteSeconds()).isEqualTo(90);
        assertThat(slot.lastPlayed()).isTrue();
        assertThat(slot.lastAccessSeconds()).isEqualTo(1_700_000_000);
    }

    @Test
    void selected_shouldShowKarmaAsNegativeReputation_andABlankTitleAsNone() {
        final SCharacterSelected actual = (SCharacterSelected) new CharacterSelectedMapper()
                .map(
                        CharacterSelected.builder()
                                .name("Alice")
                                .title("")
                                .race(Race.ELF)
                                .female(true)
                                .sp(5_000_000_000L)
                                .karma(240)
                                .gameMinute(615)
                                .build(),
                        null);

        assertThat(actual.title()).isNull();
        assertThat(actual.sex()).isEqualTo(1);
        assertThat(actual.race()).isEqualTo(1);
        assertThat(actual.sp()).isEqualTo(5_000_000_000L);
        assertThat(actual.reputation()).isEqualTo(-240);
        assertThat(actual.gameMinute()).isEqualTo(615);
    }

    @Test
    void startingClasses_shouldKeepEachStatInItsPlace() {
        final StartingClassesShown event = new StartingClassesShown(List.of(StartingClassesShown.StartingClass.builder()
                .race(Race.ELF)
                .classId(18)
                .strength(1)
                .dexterity(2)
                .constitution(3)
                .intelligence(4)
                .wit(5)
                .mentality(6)
                .build()));

        assertThat(new StartingClassesShownMapper().map(event, null))
                .isEqualTo(new SNewCharacterSuccess(List.of(SNewCharacterSuccess.Template.builder()
                        .race(1)
                        .classId(18)
                        .strength(1)
                        .dexterity(2)
                        .constitution(3)
                        .intelligence(4)
                        .wit(5)
                        .mentality(6)
                        .build())));
    }

    @Test
    void adapter_shouldCountAndNeverSend_whatTheClientCannotGetYet() {
        final SimpleMeterRegistry meters = new SimpleMeterRegistry();
        final GameConnection connection = mock(GameConnection.class);
        when(connection.metrics()).thenReturn(new NetworkMetrics(meters));
        final GameClient viewer = mock(GameClient.class);
        when(viewer.connection()).thenReturn(connection);
        final P557Adapter adapter = new P557Adapter(MAPPERS);

        assertThat(adapter.serialize(new Unmapped(), viewer, UnpooledByteBufAllocator.DEFAULT))
                .isNull();
        assertThat(adapter.serializeLegacy(new Legacy(), viewer, UnpooledByteBufAllocator.DEFAULT))
                .isNull();
        assertThat(meters.find("l2nx.network.unsupported")
                        .tags("protocol", "p557", "direction", "out")
                        .counters())
                .extracting(counter -> counter.getId().getTag("type"))
                .containsExactlyInAnyOrder(Unmapped.class.getName(), Legacy.class.getName());
    }

    @ParameterizedTest(name = "limit {0}, {1} characters -> {2}, blocked {3}")
    @CsvSource({"7, 1, 7, false", "1, 1, 1, true", "0, 0, 7, false", "0, 9, 10, false"})
    void list_shouldOfferCreation_untilTheLimitOfTheServer(int limit, int count, int shown, boolean blocked) {
        final int configured = ServerConfig.MAX_CHARACTERS_NUMBER_PER_ACCOUNT;
        ServerConfig.MAX_CHARACTERS_NUMBER_PER_ACCOUNT = limit;
        try {
            final SCharacterSelectionInfo actual =
                    (SCharacterSelectionInfo) new CharacterListShownMapper(mock(ExperienceData.class))
                            .map(
                                    CharacterListShown.builder()
                                            .login("alice")
                                            .characters(Collections.nCopies(count, summary()))
                                            .build(),
                                    null);

            assertThat(actual.maxCharacters()).isEqualTo(shown);
            assertThat(actual.creationBlocked()).isEqualTo(blocked);
        } finally {
            ServerConfig.MAX_CHARACTERS_NUMBER_PER_ACCOUNT = configured;
        }
    }

    private record Unmapped() implements ViewEvent {}

    private record Legacy() implements LegacyPacket {}

    private static CharacterSummary summary() {
        final List<CharacterSummary.PaperdollSlot> paperdoll = new ArrayList<>(Collections.nCopies(
                Inventory.PAPERDOLL_TOTALSLOTS,
                CharacterSummary.PaperdollSlot.builder().build()));
        for (int slot = 0; slot < paperdoll.size(); slot++) {
            paperdoll.set(
                    slot,
                    CharacterSummary.PaperdollSlot.builder()
                            .itemId(100 + slot)
                            .enchantLevel(slot == Inventory.PAPERDOLL_RHAND ? 300 : slot)
                            .build());
        }
        return CharacterSummary.builder()
                .name("Alice")
                .level(20)
                .exp(11_000)
                .karma(240)
                .sex(Sex.FEMALE)
                .race(Race.HUMAN)
                .augmentationId(0x5678_1234)
                .deleteTimer(ClockBridgeExtension.WALL_START
                        .plus(Duration.ofSeconds(90))
                        .toEpochMilli())
                .lastAccess(1_700_000_000_000L)
                .paperdoll(paperdoll)
                .build();
    }
}
