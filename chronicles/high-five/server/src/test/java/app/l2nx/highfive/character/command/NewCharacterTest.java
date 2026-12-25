/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyByte;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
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
import app.l2nx.highfive.character.view.CharacterCreated;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.custom.AllowedPlayerRacesConfig;
import app.l2nx.highfive.config.custom.StartingLocationConfig;
import app.l2nx.highfive.config.custom.StartingTitleConfig;
import app.l2nx.highfive.data.xml.FakePlayerData;
import app.l2nx.highfive.data.xml.InitialEquipmentData;
import app.l2nx.highfive.data.xml.InitialShortcutData;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.holders.InitialEquipment;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

/** What a character has when it is played for the first time. */
@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class NewCharacterTest {
    private static final int DAGGER = 20_000_241;
    private static final int GUIDE = 20_000_242;
    private static final Location VILLAGE = new Location(-71_338, 258_271, -3_104);

    private final CharacterService characters = mock(CharacterService.class);
    private final CharacterLoader loader = mock(CharacterLoader.class);
    private final CreateCharacterHandler handler = new CreateCharacterHandler(
            characters, loader, new LobbyQueries(EntryQueries.on(Runnable::run), mock(AggregateWriter.class)));
    private final GameClient client = mock(GameClient.class);
    private final ClientPort port = mock(ClientPort.class);
    private final Session session = mock(Session.class);
    private final PlayerPersistenceManager rows = mock(PlayerPersistenceManager.class);
    private final Disconnection leaving = mock(Disconnection.class);
    private final PlayerTemplate template = mock(PlayerTemplate.class);
    private final PlayerStat stat = mock(PlayerStat.class);
    private final HeldItems items = new HeldItems();
    private final Player created = items.player(80, 80, 1_000);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final MockedStatic<Health> health = open(Health.class);

    private final String[] forbiddenNames = PlayerConfig.FORBIDDEN_NAMES;
    private final Pattern namePattern = ServerConfig.CHARNAME_TEMPLATE_PATTERN;
    private final long startingAdena = PlayerConfig.STARTING_ADENA;
    private final byte startingLevel = PlayerConfig.STARTING_LEVEL;
    private final int startingSp = PlayerConfig.STARTING_SP;
    private final long maxAdena = PlayerConfig.MAX_ADENA;

    @BeforeEach
    void setUp() {
        PlayerConfig.FORBIDDEN_NAMES = new String[0];
        ServerConfig.CHARNAME_TEMPLATE_PATTERN = Pattern.compile(".*");
        PlayerConfig.MAX_ADENA = 1_000_000;
        PlayerConfig.STARTING_ADENA = 500;
        PlayerConfig.STARTING_LEVEL = 1;
        PlayerConfig.STARTING_SP = 0;
        allowEveryRace(true);
        items.adena();
        items.weapon(DAGGER, "bodypart", "rhand");
        items.template(GUIDE, "is_stackable", true);

        when(client.port()).thenReturn(port);
        when(client.session()).thenReturn(session);
        when(template.getRace()).thenReturn(Race.HUMAN);
        when(template.getCreationPoint()).thenReturn(VILLAGE);
        when(created.getTemplate()).thenReturn(template);
        when(created.getStat()).thenReturn(stat);
        when(created.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        answerTheInsert(Optional.empty());

        final FakePlayerData noFakePlayers = mock(FakePlayerData.class);
        open(FakePlayerData.class).when(FakePlayerData::getInstance).thenReturn(noFakePlayers);
        final PlayerTemplateData templates = mock(PlayerTemplateData.class);
        when(templates.getTemplate(anyInt())).thenReturn(template);
        open(PlayerTemplateData.class).when(PlayerTemplateData::getInstance).thenReturn(templates);
        open(PlayerPersistenceManager.class)
                .when(PlayerPersistenceManager::getInstance)
                .thenReturn(rows);
        final PlayerLifecycles lifecycles = new PlayerLifecycles(List.of());
        open(PlayerLifecycles.class).when(PlayerLifecycles::current).thenReturn(lifecycles);
        open(Player.class).when(() -> Player.create(any(), any(), any(), any())).thenReturn(created);
        open(Disconnection.class).when(() -> Disconnection.of(client, created)).thenReturn(leaving);
        final InitialEquipmentData equipment = mock(InitialEquipmentData.class);
        when(equipment.getClassEquipment(PlayerClass.FIGHTER))
                .thenReturn(List.of(piece(DAGGER, 1, true), piece(GUIDE, 3, false)));
        open(InitialEquipmentData.class).when(InitialEquipmentData::getInstance).thenReturn(equipment);
        final SkillTreeData trees = mock(SkillTreeData.class);
        when(trees.getAvailableSkills(any(), any(), anyBoolean(), anyBoolean())).thenReturn(List.of());
        open(SkillTreeData.class).when(SkillTreeData::getInstance).thenReturn(trees);
        final InitialShortcutData shortcuts = mock(InitialShortcutData.class);
        open(InitialShortcutData.class).when(InitialShortcutData::getInstance).thenReturn(shortcuts);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> World.removeObject(created));
        statics.forEach(MockedStatic::close);
        items.close();
        PlayerConfig.FORBIDDEN_NAMES = forbiddenNames;
        ServerConfig.CHARNAME_TEMPLATE_PATTERN = namePattern;
        PlayerConfig.STARTING_ADENA = startingAdena;
        PlayerConfig.STARTING_LEVEL = startingLevel;
        PlayerConfig.STARTING_SP = startingSp;
        PlayerConfig.MAX_ADENA = maxAdena;
        StartingLocationConfig.CUSTOM_STARTING_LOC = false;
        StartingTitleConfig.ENABLE_CUSTOM_STARTING_TITLE = false;
        allowEveryRace(false);
    }

    @Nested
    class Created {
        @Test
        void handle_shouldGiveTheAdenaAndTheThingsOfTheClass_andPutOnWhatIsWorn() {
            create();

            assertThat(count(Inventory.ADENA_ID)).isEqualTo(500);
            assertThat(count(DAGGER)).isEqualTo(1);
            assertThat(count(GUIDE)).isEqualTo(3);
            final List<Integer> worn = WorldLoopExtension.callInPass(() -> created.getInventory().getItems().stream()
                    .filter(Item::isEquipped)
                    .map(Item::getId)
                    .toList());
            assertThat(worn).containsExactly(DAGGER);
        }

        /** The character is saved with all of it, and only then the lobby reads it again. */
        @Test
        void handle_shouldSaveTheCharacterBeforeTheLobbyShowsIt() {
            create();

            final InOrder order = inOrder(session, loader, port, leaving, characters);
            order.verify(session).hold();
            order.verify(session).release();
            order.verify(loader).registerCreated(created);
            order.verify(leaving).storeAndDelete();
            order.verify(characters).refreshSlots(client);
            order.verify(port).emit(CharacterCreated.INSTANCE);
            health.verify(() -> Health.fill(created));
        }

        @Test
        void handle_shouldPutTheCharacterIntoItsVillage() {
            create();

            verify(created).setXYZInvisible(VILLAGE.getX(), VILLAGE.getY(), VILLAGE.getZ());
            verify(created).setTitle(null);
            verify(stat, never()).addLevel(anyByte());
            verify(stat, never()).addSp(anyLong());
        }

        @Test
        void handle_shouldFollowTheSettingsOfTheServer() {
            StartingLocationConfig.CUSTOM_STARTING_LOC = true;
            StartingLocationConfig.CUSTOM_STARTING_LOC_X = 1;
            StartingLocationConfig.CUSTOM_STARTING_LOC_Y = 2;
            StartingLocationConfig.CUSTOM_STARTING_LOC_Z = 3;
            StartingTitleConfig.ENABLE_CUSTOM_STARTING_TITLE = true;
            StartingTitleConfig.CUSTOM_STARTING_TITLE = "Recruit";
            PlayerConfig.STARTING_LEVEL = 20;
            PlayerConfig.STARTING_SP = 7;
            PlayerConfig.STARTING_ADENA = 0;

            create();

            verify(created).setXYZInvisible(1, 2, 3);
            verify(created).setTitle("Recruit");
            verify(stat).addLevel((byte) 19);
            verify(stat).addSp(7);
            assertThat(count(Inventory.ADENA_ID)).isZero();
            assertThat(count(DAGGER)).isEqualTo(1);
        }
    }

    @Nested
    class Refused {
        @Test
        void handle_shouldGiveNothing_whenTheDatabaseRefusesTheCharacter() {
            answerTheInsert(Optional.of(CreateFailure.NAME_ALREADY_EXISTS));

            create();

            verify(port).emit(new CharacterCreateFailed(CreateFailure.NAME_ALREADY_EXISTS));
            assertThat(WorldLoopExtension.callInPass(
                            () -> created.getInventory().getItems()))
                    .isEmpty();
            verify(session).release();
            verifyNoInteractions(loader, leaving);
        }

        @ParameterizedTest
        @EnumSource(
                value = Race.class,
                names = {"HUMAN", "ELF", "DARK_ELF", "ORC", "DWARF", "KAMAEL"})
        void handle_shouldRefuseARaceTheServerHasClosed(Race race) {
            when(template.getRace()).thenReturn(race);
            allowEveryRace(false);

            create();

            assertRefused();
        }

        /** The client offers the first classes only, and the longer hair to women only. */
        @ParameterizedTest(name = "class {0}, a woman: {1}, hair {2}")
        @CsvSource({"WARRIOR,false,0", "FIGHTER,false,9", "FIGHTER,true,12"})
        void handle_shouldRefuseWhatTheClientDoesNotOffer(PlayerClass playerClass, boolean female, int hairStyle) {
            create(playerClass, female, hairStyle);

            assertRefused();
        }

        private void assertRefused() {
            verify(port).emit(new CharacterCreateFailed(CreateFailure.CREATION_FAILED));
            verifyNoInteractions(rows);
        }
    }

    private void answerTheInsert(Optional<CreateFailure> refusal) {
        doAnswer(call -> {
                    call.<Consumer<Optional<CreateFailure>>>getArgument(4).accept(refusal);
                    return null;
                })
                .when(rows)
                .insertCharacter(any(), any(), any(), anyInt(), any());
    }

    private void create() {
        create(PlayerClass.FIGHTER, false, 0);
    }

    private void create(PlayerClass playerClass, boolean female, int hairStyle) {
        final CreateCharacter command = CreateCharacter.builder()
                .name("Newcomer")
                .classId(playerClass.getId())
                .female(female)
                .hairStyle(hairStyle)
                .build();
        WorldLoopExtension.runInPass(() -> handler.handle(client, command));
    }

    private long count(int template) {
        return WorldLoopExtension.<Long>callInPass(() -> created.getInventory().getInventoryItemCount(template, -1));
    }

    private static InitialEquipment piece(int id, int count, boolean equipped) {
        return new InitialEquipment(new StatSet(Map.of("id", id, "count", count, "equipped", equipped)));
    }

    private static void allowEveryRace(boolean allowed) {
        AllowedPlayerRacesConfig.ALLOW_HUMAN = allowed;
        AllowedPlayerRacesConfig.ALLOW_ELF = allowed;
        AllowedPlayerRacesConfig.ALLOW_DARKELF = allowed;
        AllowedPlayerRacesConfig.ALLOW_ORC = allowed;
        AllowedPlayerRacesConfig.ALLOW_DWARF = allowed;
        AllowedPlayerRacesConfig.ALLOW_KAMAEL = allowed;
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }
}
