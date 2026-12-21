/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock("ServerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class CursedWeaponsManagerTest {
    private boolean allowCursedWeapons;
    private File datapackRoot;

    @BeforeEach
    void setUp() {
        allowCursedWeapons = GeneralConfig.ALLOW_CURSED_WEAPONS;
        datapackRoot = ServerConfig.DATAPACK_ROOT;
        GeneralConfig.ALLOW_CURSED_WEAPONS = true;
        ServerConfig.DATAPACK_ROOT = new File(".");
    }

    @AfterEach
    void tearDown() {
        GeneralConfig.ALLOW_CURSED_WEAPONS = allowCursedWeapons;
        ServerConfig.DATAPACK_ROOT = datapackRoot;
    }

    @Nested
    class CheckDrop {
        @Test
        void checkDrop_shouldTryTheWeaponsInFileOrder() {
            final List<Integer> actual = new ArrayList<>();
            final CursedWeaponsManager manager = new CursedWeaponsManager(
                    mock(CursedWeaponRepository.class),
                    mock(CharacterRepository.class),
                    mock(ItemRepository.class),
                    mock(ItemManager.class),
                    mock(TransactionTemplate.class),
                    mock(JdbcAggregateOperations.class));

            try (MockedConstruction<CursedWeapon> _ = mockConstruction(CursedWeapon.class, (weapon, context) -> {
                final int itemId = (Integer) context.arguments().get(0);
                when(weapon.checkDrop(any(), any())).thenAnswer(_ -> {
                    actual.add(itemId);
                    return false;
                });
            })) {
                WorldLoopExtension.runInPass(() -> {
                    manager.init();
                    manager.checkDrop(mock(Attackable.class), mock(Player.class));
                });
            }

            assertThat(actual).containsExactly(8190, 8689);
        }
    }

    @Nested
    class RemoveFromOfflinePlayer {
        private final int holder = 268_500_001;
        private final UUID holderId = UUID.randomUUID();
        private final ItemRepository items = mock(ItemRepository.class);
        private final CharacterRepository characters = mock(CharacterRepository.class);
        private final CursedWeaponRepository weapons = mock(CursedWeaponRepository.class);
        private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);

        /** @return the write of the absent holder, which the manager handed to the persistence */
        private Consumer<UUID> absentWrite() {
            final TransactionTemplate transactions = mock(TransactionTemplate.class);
            doAnswer(call -> {
                        call.<Consumer<TransactionStatus>>getArgument(0).accept(null);
                        return null;
                    })
                    .when(transactions)
                    .executeWithoutResult(any());
            final CursedWeaponsManager manager = new CursedWeaponsManager(
                    weapons,
                    characters,
                    items,
                    mock(ItemManager.class),
                    transactions,
                    mock(JdbcAggregateOperations.class));
            final CursedWeapon weapon = mock(CursedWeapon.class);
            when(weapon.getItemId()).thenReturn(8190);
            when(weapon.getPlayerKarma()).thenReturn(10);
            when(weapon.getPlayerPkKills()).thenReturn(2);

            try (MockedStatic<PlayerPersistenceManager> bridge = mockStatic(PlayerPersistenceManager.class)) {
                bridge.when(PlayerPersistenceManager::getInstance).thenReturn(persistence);
                WorldLoopExtension.runInPass(() -> manager.removeFromOfflinePlayer(weapon, holder));
            }
            final ArgumentCaptor<Consumer<UUID>> absent = ArgumentCaptor.captor();
            verify(persistence).applyToCharacter(eq(holder), any(), absent.capture());
            return absent.getValue();
        }

        @Test
        void removeFromOfflinePlayer_shouldTakeTheWeaponAndGiveBackTheKarma_asAWriteOfTheAbsentCharacter() {
            final Consumer<UUID> absent = absentWrite();
            verifyNoInteractions(items, characters, weapons);

            absent.accept(holderId);

            verify(items).deleteByOwner(holderId, 8190);
            verify(characters).updateKarmaAndPkKills(holderId, 10, 2);
            verify(weapons).deleteById(8190);
        }

        @Test
        void removeFromOfflinePlayer_shouldLogNoWarning_whenARepeatedWriteFindsTheWeaponGone() {
            when(items.deleteByOwner(holderId, 8190)).thenReturn(0);
            when(characters.updateKarmaAndPkKills(holderId, 10, 2)).thenReturn(true);
            final Logger logger = (Logger) LoggerFactory.getLogger(CursedWeaponsManager.class);
            final ListAppender<ILoggingEvent> appender = new ListAppender<>();
            appender.start();
            logger.addAppender(appender);
            try {
                absentWrite().accept(holderId);
            } finally {
                logger.detachAppender(appender);
            }

            assertThat(appender.list).noneMatch(event -> event.getLevel() == Level.WARN);
        }
    }
}
