/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterClanAlly;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.olympiad.HeroDiaryRepository;
import app.l2nx.highfive.repository.olympiad.HeroRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HeroTest {
    private static final int CHARACTER_ID = 268_480_000;
    private static final int CLAN_ID = 268_435_456;
    private static final int ALLY_ID = 7;

    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final ClanTable clanTable = mock(ClanTable.class);
    private final WorldMail worldMail = mock(WorldMail.class);

    private MockedStatic<ClanTable> clanTableBridge;
    private Hero hero;

    @BeforeEach
    void createHero() {
        clanTableBridge = mockStatic(ClanTable.class);
        clanTableBridge.when(ClanTable::getInstance).thenReturn(clanTable);
        hero = new Hero(
                mock(HeroRepository.class),
                mock(HeroDiaryRepository.class),
                mock(OlympiadFightRepository.class),
                characters,
                mock(ItemRepository.class),
                worldMail);
    }

    @AfterEach
    void releaseClanTable() {
        clanTableBridge.close();
    }

    @Nested
    class ProcessHeros {
        @Test
        void processHeros_shouldUseNoClanDefaults_whenClanIsGone() {
            when(characters.findClanAndAlly(CHARACTER_ID))
                    .thenReturn(Optional.of(new CharacterClanAlly(CLAN_ID, ALLY_ID)));
            when(clanTable.getClan(CLAN_ID)).thenReturn(null);
            final StatSet stats = new StatSet();

            hero.processHeros(CHARACTER_ID, stats);

            assertThat(stats.contains(Hero.CLAN_NAME)).isFalse();
            assertThat(stats.contains(Hero.ALLY_NAME)).isFalse();
            assertThat(stats.getInt(Hero.CLAN_CREST)).isZero();
            assertThat(stats.getInt(Hero.ALLY_CREST)).isZero();
        }

        @Test
        void processHeros_shouldCopyClanAndAlly_whenClanExists() {
            final Clan clan = mock(Clan.class);
            when(clan.getName()).thenReturn("Clan");
            when(clan.getCrestId()).thenReturn(11);
            when(clan.getAllyName()).thenReturn("Ally");
            when(clan.getAllyCrestId()).thenReturn(22);
            when(characters.findClanAndAlly(CHARACTER_ID))
                    .thenReturn(Optional.of(new CharacterClanAlly(CLAN_ID, ALLY_ID)));
            when(clanTable.getClan(CLAN_ID)).thenReturn(clan);
            final StatSet stats = new StatSet();

            hero.processHeros(CHARACTER_ID, stats);

            assertThat(stats.getString(Hero.CLAN_NAME)).isEqualTo("Clan");
            assertThat(stats.getInt(Hero.CLAN_CREST)).isEqualTo(11);
            assertThat(stats.getString(Hero.ALLY_NAME)).isEqualTo("Ally");
            assertThat(stats.getInt(Hero.ALLY_CREST)).isEqualTo(22);
        }
    }

    @Nested
    class ComputeNewHeroes {
        @Test
        void computeNewHeroes_shouldPurgeTheHeroItemsInMail_throughTheMailLedger() {
            WorldLoopExtension.runInPass(() -> hero.computeNewHeroes(List.of()));

            final ArgumentCaptor<List<Integer>> templates = ArgumentCaptor.captor();
            verify(worldMail).purgeItemTemplates(templates.capture());
            assertThat(templates.getValue()).contains(6842, 6611, 9390);
        }
    }

    @Nested
    class GetHeroes {
        @Test
        void getHeroes_shouldBeReadOnly() {
            assertThatThrownBy(() ->
                            WorldLoopExtension.runInPass(() -> hero.getHeroes().put(CHARACTER_ID, new StatSet())))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
