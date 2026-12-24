/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.autoplay.AutoPlaySettings;
import app.l2nx.highfive.autoplay.repository.AutoPlaySettingsTable;
import app.l2nx.highfive.autoplay.repository.AutoUseTable;
import app.l2nx.highfive.autoplay.repository.CharacterAutoPlaySettingsRepository;
import app.l2nx.highfive.autoplay.repository.CharacterAutoUseRepository;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.AutoPlaySettingsHolder;
import app.l2nx.highfive.entity.actor.holders.player.AutoUseSettingsHolder;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AutoPlayTaskManager;
import app.l2nx.highfive.taskmanagers.AutoUseTaskManager;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("AutoPlayConfig")
class AutoPlaySettingsTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final AutoUseTable uses = new AutoUseTable(DATA.repository(CharacterAutoUseRepository.class));
    private final AutoPlaySettingsTable settings =
            new AutoPlaySettingsTable(DATA.repository(CharacterAutoPlaySettingsRepository.class));
    private final PlayerLifecycle autoPlay = new AutoPlaySettings(uses, settings);
    private final UUID characterId = insertCharacter();
    private final boolean enabled = AutoPlayConfig.ENABLE_AUTO_PLAY;
    private final boolean resumed = AutoPlayConfig.RESUME_AUTO_PLAY;

    @AfterEach
    void restoreConfig() {
        AutoPlayConfig.ENABLE_AUTO_PLAY = enabled;
        AutoPlayConfig.RESUME_AUTO_PLAY = resumed;
    }

    private Player load() {
        final Player player = mock(Player.class);
        when(player.getCharacterId()).thenReturn(characterId);
        when(player.getAutoUseSettings()).thenReturn(new AutoUseSettingsHolder());
        when(player.getAutoPlaySettings()).thenReturn(new AutoPlaySettingsHolder());
        autoPlay.loaded(player, SavedRows.read(List.of(uses, settings), characterId));
        return player;
    }

    private void save(Player player) {
        DATA.template().insertAll(uses.rows(player));
        DATA.template().insertAll(settings.rows(player));
    }

    @Test
    void settings_shouldComeBackAsTheyWereSaved_theSkillsInTheirOrder() {
        WorldLoopExtension.runInPass(() -> {
            final Player player = load();
            assertThat(uses.rows(player)).as("nothing chosen").isEmpty();
            assertThat(settings.rows(player)).as("nothing changed").isEmpty();
            final AutoUseSettingsHolder used = player.getAutoUseSettings();
            used.addAutoAction(2);
            used.addAutoBuff(1204);
            List.of(1177, 3, 56).forEach(used::addAutoSkill);
            used.addAutoSupplyItem(1374);
            used.setAutoPotionItem(1539);
            final AutoPlaySettingsHolder held = player.getAutoPlaySettings();
            held.setPickup(false);
            held.setNextTargetMode(3);
            held.setShortRange(true);
            held.setRespectfulHunting(false);
            held.setAutoPotionPercent(30);
            save(player);

            final Player loaded = load();

            assertThat(List.copyOf(loaded.getAutoUseSettings().getAutoSkills())).containsExactly(1177, 3, 56);
            assertThat(uses.rows(loaded)).isEqualTo(uses.rows(player)).hasSize(7);
            assertThat(settings.rows(loaded)).isEqualTo(settings.rows(player)).hasSize(1);
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void entered_shouldGoOnWithTheHuntTheCharacterWasSavedIn_whenTheServerAllowsIt(boolean allowed) {
        AutoPlayConfig.ENABLE_AUTO_PLAY = true;
        AutoPlayConfig.RESUME_AUTO_PLAY = allowed;
        final AutoPlayTaskManager hunts = mock(AutoPlayTaskManager.class);
        final AutoUseTaskManager use = mock(AutoUseTaskManager.class);
        final Player loaded = WorldLoopExtension.callInPass(() -> {
            final Player hunting = load();
            when(hunting.isAutoPlaying()).thenReturn(true);
            save(hunting);
            return load();
        });

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<AutoPlayTaskManager> ofHunts = mockStatic(AutoPlayTaskManager.class);
                    MockedStatic<AutoUseTaskManager> ofUse = mockStatic(AutoUseTaskManager.class)) {
                ofHunts.when(AutoPlayTaskManager::getInstance).thenReturn(hunts);
                ofUse.when(AutoUseTaskManager::getInstance).thenReturn(use);
                autoPlay.entered(loaded);
                autoPlay.entered(loaded);
            }
        });

        verify(hunts, allowed ? times(1) : never()).startAutoPlay(loaded);
        verify(use, allowed ? times(1) : never()).startAutoUseTask(loaded);
    }
}
