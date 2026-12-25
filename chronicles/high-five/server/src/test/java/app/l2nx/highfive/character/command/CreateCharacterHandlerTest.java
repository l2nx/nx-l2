/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.query.EntryQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.highfive.character.LobbyQueries;
import app.l2nx.highfive.character.view.CharacterCreateFailed;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.custom.AllowedPlayerRacesConfig;
import app.l2nx.highfive.data.xml.FakePlayerData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.logging.RecordedLogs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class CreateCharacterHandlerTest {
    private static final int OBJECT_ID = 7;

    private final AggregateWriter saves = mock(AggregateWriter.class);
    private final CreateCharacterHandler handler = new CreateCharacterHandler(
            mock(CharacterService.class),
            mock(CharacterLoader.class),
            new LobbyQueries(EntryQueries.on(Runnable::run), saves));
    private final GameClient client = mock(GameClient.class);
    private final ClientPort port = mock(ClientPort.class);
    private final IdManager ids = mock(IdManager.class);
    private final PlayerPersistenceManager rows = mock(PlayerPersistenceManager.class);
    private final PlayerLifecycle slice = mock(PlayerLifecycle.class);
    private final Player created = mock(Player.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final String[] forbiddenNames = PlayerConfig.FORBIDDEN_NAMES;
    private final Pattern namePattern = ServerConfig.CHARNAME_TEMPLATE_PATTERN;
    private final boolean humansAllowed = AllowedPlayerRacesConfig.ALLOW_HUMAN;

    @BeforeEach
    void setUp() {
        PlayerConfig.FORBIDDEN_NAMES = new String[0];
        ServerConfig.CHARNAME_TEMPLATE_PATTERN = Pattern.compile(".*");
        AllowedPlayerRacesConfig.ALLOW_HUMAN = true;
        when(client.port()).thenReturn(port);
        when(client.session()).thenReturn(mock(Session.class));
        when(created.getObjectId()).thenReturn(OBJECT_ID);
        final PlayerTemplate template = mock(PlayerTemplate.class);
        when(template.getRace()).thenReturn(Race.HUMAN);
        final PlayerTemplateData templates = mock(PlayerTemplateData.class);
        when(templates.getTemplate(anyInt())).thenReturn(template);
        final PlayerLifecycles lifecycles = new PlayerLifecycles(List.of(slice));

        final MockedStatic<FakePlayerData> fakePlayers = mockStatic(FakePlayerData.class);
        statics.add(fakePlayers);
        final FakePlayerData noFakePlayers = mock(FakePlayerData.class);
        fakePlayers.when(FakePlayerData::getInstance).thenReturn(noFakePlayers);
        final MockedStatic<PlayerTemplateData> templateData = mockStatic(PlayerTemplateData.class);
        statics.add(templateData);
        templateData.when(PlayerTemplateData::getInstance).thenReturn(templates);
        final MockedStatic<IdManager> idManager = mockStatic(IdManager.class);
        statics.add(idManager);
        idManager.when(IdManager::getInstance).thenReturn(ids);
        final MockedStatic<PlayerPersistenceManager> persistence = mockStatic(PlayerPersistenceManager.class);
        statics.add(persistence);
        persistence.when(PlayerPersistenceManager::getInstance).thenReturn(rows);
        final MockedStatic<PlayerLifecycles> bridge = mockStatic(PlayerLifecycles.class);
        statics.add(bridge);
        bridge.when(PlayerLifecycles::current).thenReturn(lifecycles);
        final MockedStatic<Player> players = mockStatic(Player.class);
        statics.add(players);
        players.when(() -> Player.create(eq(template), any(), eq("Newcomer"), any()))
                .thenReturn(created);
    }

    @AfterEach
    void tearDown() {
        statics.forEach(MockedStatic::close);
        PlayerConfig.FORBIDDEN_NAMES = forbiddenNames;
        ServerConfig.CHARNAME_TEMPLATE_PATTERN = namePattern;
        AllowedPlayerRacesConfig.ALLOW_HUMAN = humansAllowed;
    }

    private void create() {
        create("Newcomer", 0, 0, 0);
    }

    private void create(String name, int face, int hairStyle, int hairColor) {
        final CreateCharacter command = CreateCharacter.builder()
                .name(name)
                .classId(PlayerClass.FIGHTER.getId())
                .face(face)
                .hairStyle(hairStyle)
                .hairColor(hairColor)
                .build();
        WorldLoopExtension.runInPass(() -> handler.handle(client, command));
    }

    @Nested
    class Handle {
        @ParameterizedTest
        @CsvSource({"'', 0, 0, 0", "Newcomer, -1, 0, 0", "Newcomer, 0, -1, 0", "Newcomer, 0, 0, -1"})
        void handle_shouldRefuse_whenTheNameIsEmptyOrTheLooksDoNotExist(
                String name, int face, int hairStyle, int hairColor) {
            create(name, face, hairStyle, hairColor);

            verify(port).emit(any(CharacterCreateFailed.class));
            verifyNoInteractions(rows);
        }

        @Test
        void handle_shouldReportOnlyWhatTheLimitLetsThrough_whicheverLooksTheClientSends() {
            when(client.mayReport("CreateCharacter")).thenReturn(true, false);

            try (RecordedLogs logs = RecordedLogs.of(CreateCharacterHandler.class)) {
                create("Newcomer", -1, 0, 0);
                create("Newcomer", 0, -1, 0);
                create("Newcomer", 0, 0, -1);

                assertThat(logs.events()).hasSize(1);
            }
            verify(port, times(3)).emit(any(CharacterCreateFailed.class));
        }

        @Test
        void handle_shouldRefuseBeforeAnythingIsStored_whenASliceCannotBuildItsComponent() {
            doThrow(new IllegalStateException("broken slice")).when(slice).loaded(created, SavedRows.NONE);

            create();

            verify(port).emit(new CharacterCreateFailed(CreateFailure.CREATION_FAILED));
            verify(ids).releaseId(OBJECT_ID);
            verifyNoInteractions(rows);
        }

        @Test
        void handle_shouldFreeTheIdOfTheNewPlayer_whenTheInsertIsRefused() {
            doAnswer(call -> {
                        call.<Consumer<Optional<CreateFailure>>>getArgument(4)
                                .accept(Optional.of(CreateFailure.NAME_ALREADY_EXISTS));
                        return null;
                    })
                    .when(rows)
                    .insertCharacter(any(), any(), any(), anyInt(), any());

            create();

            verify(port).emit(new CharacterCreateFailed(CreateFailure.NAME_ALREADY_EXISTS));
            verify(ids).releaseId(OBJECT_ID);
        }
    }
}
