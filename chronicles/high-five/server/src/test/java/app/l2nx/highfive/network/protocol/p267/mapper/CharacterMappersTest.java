/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.highfive.character.DeleteFailure;
import app.l2nx.highfive.character.view.CharacterCreateFailed;
import app.l2nx.highfive.character.view.CharacterCreated;
import app.l2nx.highfive.character.view.CharacterDeleteFailed;
import app.l2nx.highfive.character.view.CharacterDeleted;
import app.l2nx.highfive.character.view.CharacterListShown;
import app.l2nx.highfive.character.view.CharacterSelected;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.character.view.RestartAnswered;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.login.view.AuthenticationFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p267.serverpackets.SCharacterCreateFail;
import app.l2nx.protocol.game.p267.serverpackets.SCharacterCreateSuccess;
import app.l2nx.protocol.game.p267.serverpackets.SCharacterDeleteFail;
import app.l2nx.protocol.game.p267.serverpackets.SCharacterDeleteSuccess;
import app.l2nx.protocol.game.p267.serverpackets.SCharacterSelected;
import app.l2nx.protocol.game.p267.serverpackets.SCharacterSelectionInfo;
import app.l2nx.protocol.game.p267.serverpackets.SLoginResult;
import app.l2nx.protocol.game.p267.serverpackets.SLogoutOk;
import app.l2nx.protocol.game.p267.serverpackets.SRestartResponse;
import app.l2nx.protocol.game.p267.serverpackets.SServerClose;
import app.l2nx.protocol.game.p267.serverpackets.reason.CharCreateFailReason;
import app.l2nx.protocol.game.p267.serverpackets.reason.CharDeleteFailReason;
import app.l2nx.protocol.game.p267.serverpackets.reason.LoginFailReason;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class CharacterMappersTest {
    private static final P267Mappers MAPPERS = new P267Mappers(List.of(
            new CharacterCreatedMapper(),
            new CharacterCreateFailedMapper(),
            new CharacterDeletedMapper(),
            new CharacterDeleteFailedMapper(),
            new ServerClosedMapper(),
            new WorldLeftMapper(),
            new RestartAnsweredMapper()));
    private static final int LEVEL = 20;
    private static final long LEVEL_EXP = 10_000;
    private static final long NEXT_LEVEL_EXP = 14_000;

    @Nested
    class AuthenticationFailedMapping {
        @Test
        void map_shouldBeLoginFailWithSystemErrorLoginLater() {
            assertThat(new AuthenticationFailedMapper().map(AuthenticationFailed.INSTANCE))
                    .isEqualTo(new SLoginResult(LoginFailReason.SYSTEM_ERROR_LOGIN_LATER));
        }

        @Test
        void serialize_shouldWriteTheLoginFailFrame() {
            final ByteBuf frame = new P267Mappers(List.of(new AuthenticationFailedMapper()))
                    .serialize(AuthenticationFailed.INSTANCE, null, UnpooledByteBufAllocator.DEFAULT)
                    .getFirst();
            try {
                assertThat(HexFormat.of().formatHex(ByteBufUtil.getBytes(frame, 2, frame.readableBytes() - 2)))
                        .isEqualTo("0a" + "01000000");
            } finally {
                frame.release();
            }
        }
    }

    @Nested
    class CharacterListShownMapping {
        @Test
        void map_shouldWriteTheCountsOfAnEmptyList() {
            final CharacterListShown event = CharacterListShown.builder()
                    .login("alice")
                    .playOk1(7)
                    .characters(List.of())
                    .activeSlot(CharacterListShown.NO_SLOT)
                    .build();

            assertThat(new CharacterListShownMapper(mock(ExperienceData.class)).map(event))
                    .usingRecursiveComparison()
                    .isEqualTo(new SCharacterSelectionInfo(ServerConfig.MAX_CHARACTERS_NUMBER_PER_ACCOUNT, List.of()));
        }

        @Test
        void map_shouldDeriveTheWireValuesOfASlot() {
            final CharacterSummary marked = summary()
                    .deleteTimer(ClockBridgeExtension.WALL_START
                            .plus(Duration.ofSeconds(90))
                            .toEpochMilli())
                    .build();
            final CharacterSummary due = summary()
                    .deleteTimer(ClockBridgeExtension.WALL_START
                            .minus(Duration.ofMinutes(5))
                            .toEpochMilli())
                    .build();
            final CharacterSummary banned = summary().banned(true).build();
            final CharacterListShown event = CharacterListShown.builder()
                    .login("alice")
                    .playOk1(7)
                    .characters(List.of(marked, due, banned))
                    .activeSlot(2)
                    .build();

            final ExperienceData experience = mock(ExperienceData.class);
            when(experience.getExpForLevel(LEVEL)).thenReturn(LEVEL_EXP);
            when(experience.getExpForLevel(LEVEL + 1)).thenReturn(NEXT_LEVEL_EXP);

            assertThat(new CharacterListShownMapper(experience).map(event))
                    .usingRecursiveComparison()
                    .isEqualTo(new SCharacterSelectionInfo(
                            ServerConfig.MAX_CHARACTERS_NUMBER_PER_ACCOUNT,
                            List.of(
                                    slot().deleteSeconds(90).active(false).build(),
                                    slot().deleteSeconds(1).active(false).build(),
                                    slot().deleteSeconds(-1).active(true).build())));
        }
    }

    @Nested
    class SelectionEventsMapping {
        @Test
        void map_shouldBeCharCreateOk_whenTheCharacterIsCreated() {
            assertThat(new CharacterCreatedMapper().map(CharacterCreated.INSTANCE))
                    .isEqualTo(SCharacterCreateSuccess.INSTANCE);
        }

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
            "CREATION_FAILED, REASON_CREATION_FAILED",
            "TOO_MANY_CHARACTERS, REASON_TOO_MANY_CHARACTERS",
            "NAME_ALREADY_EXISTS, REASON_NAME_ALREADY_EXISTS",
            "NAME_TOO_LONG, REASON_16_ENG_CHARS",
            "INCORRECT_NAME, REASON_INCORRECT_NAME"
        })
        void map_shouldCarryTheClientReason_whenTheCharacterCreateFailed(
                CreateFailure failure, CharCreateFailReason expected) {
            assertThat(new CharacterCreateFailedMapper().map(new CharacterCreateFailed(failure)))
                    .isEqualTo(new SCharacterCreateFail(expected));
        }

        @Test
        void map_shouldBeCharDeleteSuccess_whenTheCharacterIsDeleted() {
            assertThat(new CharacterDeletedMapper().map(CharacterDeleted.INSTANCE))
                    .isEqualTo(SCharacterDeleteSuccess.INSTANCE);
        }

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
            "CLAN_MEMBER, REASON_YOU_MAY_NOT_DELETE_CLAN_MEMBER",
            "CLAN_LEADER, REASON_CLAN_LEADERS_MAY_NOT_BE_DELETED",
            "LOADED, REASON_DELETION_FAILED"
        })
        void map_shouldCarryTheClientReason_whenTheCharacterDeleteFailed(
                DeleteFailure failure, CharDeleteFailReason expected) {
            assertThat(new CharacterDeleteFailedMapper().map(new CharacterDeleteFailed(failure)))
                    .isEqualTo(new SCharacterDeleteFail(expected));
        }

        @Test
        void map_shouldBeTheirFixedPackets_whenTheServerClosedOrTheWorldLeft() {
            assertThat(new ServerClosedMapper().map(ServerClosed.INSTANCE)).isEqualTo(SServerClose.INSTANCE);
            assertThat(new WorldLeftMapper().map(WorldLeft.INSTANCE)).isEqualTo(SLogoutOk.INSTANCE);
        }

        @Test
        void map_shouldCarryEveryValueOfTheEvent_whenTheCharacterIsSelected() {
            final CharacterSelected event = CharacterSelected.builder()
                    .name("Alice")
                    .playerHandle(0x10000001)
                    .title("Knight")
                    .playOk1(7)
                    .clanId(0)
                    .female(true)
                    .race(Race.ELF)
                    .classId(18)
                    .x(-71338)
                    .y(258271)
                    .z(-3104)
                    .currentHp(80.5)
                    .currentMp(30.25)
                    .sp(1234L)
                    .exp(5000L)
                    .level(20)
                    .karma(0)
                    .pkKills(1)
                    .intelligence(21)
                    .strength(40)
                    .constitution(43)
                    .mentality(25)
                    .dexterity(30)
                    .wit(11)
                    .gameMinute(615)
                    .build();

            assertThat(new CharacterSelectedMapper().map(event))
                    .isEqualTo(SCharacterSelected.builder()
                            .name("Alice")
                            .objectId(0x10000001)
                            .title("Knight")
                            .playOk1(7)
                            .clanId(0)
                            .female(true)
                            .race(Race.ELF.ordinal())
                            .classId(18)
                            .x(-71338)
                            .y(258271)
                            .z(-3104)
                            .currentHp(80.5)
                            .currentMp(30.25)
                            .sp(1234)
                            .exp(5000L)
                            .level(20)
                            .karma(0)
                            .pkKills(1)
                            .intelligence(21)
                            .strength(40)
                            .constitution(43)
                            .mentality(25)
                            .dexterity(30)
                            .wit(11)
                            .gameMinute(615)
                            .build());
        }

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
            "CHARACTER_CREATED, 0f01000000",
            "CHARACTER_CREATE_FAILED, 1003000000",
            "CHARACTER_DELETED, 1d",
            "CHARACTER_DELETE_FAILED, 1e03000000",
            "SERVER_CLOSED, 20",
            "WORLD_LEFT, 84"
        })
        void serialize_shouldWriteTheFrameThroughTheAdapterTable(SelectionEvent event, String expected) {
            assertThat(payload(event.event)).isEqualTo(expected);
        }
    }

    @Nested
    class RestartAnsweredMapping {
        @Test
        void map_shouldCarryTheAnswer() {
            final RestartAnsweredMapper mapper = new RestartAnsweredMapper();

            assertThat(mapper.map(RestartAnswered.ACCEPTED)).isEqualTo(new SRestartResponse(true));
            assertThat(mapper.map(RestartAnswered.REFUSED)).isEqualTo(new SRestartResponse(false));
        }

        @Test
        void serialize_shouldWriteTheRestartResponseFrame() {
            assertThat(payload(RestartAnswered.ACCEPTED)).isEqualTo("7101000000");
            assertThat(payload(RestartAnswered.REFUSED)).isEqualTo("7100000000");
        }
    }

    private enum SelectionEvent {
        CHARACTER_CREATED(CharacterCreated.INSTANCE),
        CHARACTER_CREATE_FAILED(new CharacterCreateFailed(CreateFailure.NAME_TOO_LONG)),
        CHARACTER_DELETED(CharacterDeleted.INSTANCE),
        CHARACTER_DELETE_FAILED(new CharacterDeleteFailed(DeleteFailure.CLAN_LEADER)),
        SERVER_CLOSED(ServerClosed.INSTANCE),
        WORLD_LEFT(WorldLeft.INSTANCE);

        private final ViewEvent event;

        SelectionEvent(ViewEvent event) {
            this.event = event;
        }
    }

    private static String payload(ViewEvent event) {
        final ByteBuf frame =
                MAPPERS.serialize(event, null, UnpooledByteBufAllocator.DEFAULT).getFirst();
        try {
            return HexFormat.of()
                    .formatHex(ByteBufUtil.getBytes(frame, Frames.HEADER, frame.readableBytes() - Frames.HEADER));
        } finally {
            frame.release();
        }
    }

    /** A weapon enchanted to 300 (the client shows at most 127) and a chest piece. */
    private static List<CharacterSummary.PaperdollSlot> paperdoll() {
        final List<CharacterSummary.PaperdollSlot> paperdoll = new ArrayList<>(Collections.nCopies(
                Inventory.PAPERDOLL_TOTALSLOTS,
                CharacterSummary.PaperdollSlot.builder().build()));
        paperdoll.set(
                Inventory.PAPERDOLL_RHAND,
                CharacterSummary.PaperdollSlot.builder()
                        .objectId(0x10000002)
                        .itemId(2369)
                        .enchantLevel(300)
                        .build());
        paperdoll.set(
                Inventory.PAPERDOLL_CHEST,
                CharacterSummary.PaperdollSlot.builder().itemId(1146).build());
        return paperdoll;
    }

    private static CharacterSummary.CharacterSummaryBuilder summary() {
        return CharacterSummary.builder()
                .objectId(0x10000001)
                .name("Alice")
                .accessLevel(0)
                .level(LEVEL)
                .exp(LEVEL_EXP + 1_000)
                .sp(1_234)
                .maxHp(96)
                .currentHp(80.5)
                .maxMp(40)
                .currentMp(30.25)
                .karma(0)
                .pkKills(1)
                .pvpKills(2)
                .face(0)
                .hairStyle(1)
                .hairColor(2)
                .sex(Sex.FEMALE)
                .race(Race.HUMAN)
                .clanId(0)
                .classId(0)
                .baseClassId(0)
                .x(-71338)
                .y(258271)
                .z(-3104)
                .vitalityPoints(20_000)
                .augmentationId(0)
                .lastAccess(1)
                .paperdoll(paperdoll());
    }

    private static SCharacterSelectionInfo.Slot.SlotBuilder slot() {
        final List<Integer> items = Arrays.stream(ServerPacket.paperdollOrder())
                .mapToObj(slot -> paperdoll().get(slot).itemId())
                .toList();
        return SCharacterSelectionInfo.Slot.builder()
                .name("Alice")
                .objectId(0x10000001)
                .login("alice")
                .playOk1(7)
                .clanId(0)
                .sex(Sex.FEMALE.ordinal())
                .race(Race.HUMAN.ordinal())
                .baseClassId(0)
                .x(-71338)
                .y(258271)
                .z(-3104)
                .currentHp(80.5)
                .currentMp(30.25)
                .sp(1_234)
                .exp(LEVEL_EXP + 1_000)
                .expPercent(0.25f)
                .level(LEVEL)
                .karma(0)
                .pkKills(1)
                .pvpKills(2)
                .paperdollItemIds(items)
                .hairStyle(1)
                .hairColor(2)
                .face(0)
                .maxHp(96)
                .maxMp(40)
                .classId(0)
                .enchantEffect(127)
                .augmentationId(0)
                .vitalityPoints(20_000);
    }
}
