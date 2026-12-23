/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class SubclassDialogTest {
    private final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
    private final VillageMaster trainer = mock(VillageMaster.class);
    private final OlympiadManager olympiad = mock(OlympiadManager.class);
    private MockedStatic<HtmCache> pages;
    private MockedStatic<OlympiadManager> olympiads;
    private MockedStatic<Subclasses> subclasses;

    /** A knight by a subclass at the first place, who waits for an Olympiad game. */
    @BeforeEach
    void playerFacesTheTrainer() {
        final Subclass knight = mock(Subclass.class);
        when(knight.getPlayerClass()).thenReturn(PlayerClass.KNIGHT);
        when(player.getTransformation()).thenReturn(null);
        when(player.isInventoryUnder90(true)).thenReturn(true);
        when(player.getClient().getFloodProtectors().canChangeSubclass()).thenReturn(true);
        when(knight.getClassIndex()).thenReturn(1);
        WorldLoopExtension.runInPass(() -> PlayerClasses.put(player, knight));
        when(trainer.checkVillageMaster(any())).thenReturn(true);
        when(olympiad.isRegisteredInComp(player)).thenReturn(true);

        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1));
        pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(cache);
        olympiads = mockStatic(OlympiadManager.class);
        olympiads.when(OlympiadManager::getInstance).thenReturn(olympiad);
        subclasses = mockStatic(Subclasses.class);
    }

    @AfterEach
    void release() {
        pages.close();
        olympiads.close();
        subclasses.close();
    }

    private void click(String command) {
        WorldLoopExtension.runInPass(() -> SubclassDialog.answer(trainer, player, command));
    }

    // The player has no subclasses to list in this state, which leads to the page that says so.
    @ParameterizedTest
    @ValueSource(strings = {"Subclass 0", "Subclass 2", "Subclass 3"})
    void looking_shouldKeepThePlayerInTheOlympiadQueue(String command) {
        click(command);

        verify(player).showHtml(any());
        verify(olympiad, never()).unRegisterNoble(any());
    }

    @Test
    void change_shouldTakeThePlayerOffTheOlympiadQueue() {
        subclasses.when(() -> Subclasses.change(player, 1)).thenReturn(true);

        click("Subclass 5 1");

        verify(olympiad).unRegisterNoble(player);
        verify(player).tell(MessageKey.YOU_HAVE_SUCCESSFULLY_SWITCHED_TO_YOUR_SUBCLASS);
    }

    @Test
    void change_shouldSayNothing_whenItIsRefused() {
        click("Subclass 5 1");

        subclasses.verify(() -> Subclasses.change(player, 1));
        verify(olympiad, never()).unRegisterNoble(any());
        verify(player, never()).tell(any(MessageKey.class));
    }
}
