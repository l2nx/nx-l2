/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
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
                    mock(ItemManager.class),
                    mock(TransactionTemplate.class));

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
}
