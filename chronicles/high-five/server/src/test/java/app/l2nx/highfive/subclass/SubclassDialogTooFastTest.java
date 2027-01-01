/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.ClassInfoHolder;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import app.l2nx.highfive.util.PacketLimit;
import java.util.EnumSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** Clicks that change nothing and are answered all the same. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SubclassDialogTooFastTest {
    private final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
    private final VillageMaster trainer = mock(VillageMaster.class);
    private final MockedStatic<Subclasses> subclasses = mockStatic(Subclasses.class);
    private final MockedStatic<SubclassRules> rules = mockStatic(SubclassRules.class);

    @BeforeEach
    void hasASubclass() {
        when(player.isInventoryUnder90(true)).thenReturn(true);
        WorldLoopExtension.runInPass(
                () -> PlayerClasses.put(player, new Subclass(PlayerClass.KNIGHT.getId(), 0, 0, (byte) 40, 1)));
    }

    @AfterEach
    void close() {
        subclasses.close();
        rules.close();
    }

    private void click(String command) {
        WorldLoopExtension.runInPass(() -> SubclassDialog.answer(trainer, player, command));
    }

    private void clickIsInTime() {
        when(player.getClient().getFloodProtectors().admits(PacketLimit.SUBCLASS))
                .thenReturn(true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Subclass 4 5", "Subclass 5 1", "Subclass 7 1 5"})
    void answer_shouldSaySo_whenTheClickComesTooSoon(String command) {
        click(command);

        verify(player).tell(ServerText.DOING_THAT_TOO_FAST);
        verify(player, never()).showHtml(any());
        subclasses.verifyNoInteractions();
    }

    @Test
    void replace_shouldShowWhatIsOffered_whenTheClassIsNot() {
        clickIsInTime();
        rules.when(() -> SubclassRules.available(player, trainer)).thenReturn(EnumSet.of(PlayerClass.WARLORD));

        try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
                MockedStatic<ClassListData> names = mockStatic(ClassListData.class)) {
            final HtmCache cache = mock(HtmCache.class);
            when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1) + " %list%");
            pages.when(HtmCache::getInstance).thenReturn(cache);
            final ClassListData classes = mock(ClassListData.class);
            when(classes.getClass(anyInt())).thenReturn(new ClassInfoHolder(PlayerClass.WARLORD, "Warlord"));
            names.when(ClassListData::getInstance).thenReturn(classes);

            click("Subclass 7 1 5");
        }

        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player).showHtml(page.capture());
        assertThat(WorldLoopExtension.callInPass(() -> page.getValue().shown().html()))
                .contains("SubClass_ModifyChoice1.htm", "_Subclass 7 1 3\"", ">Warlord<");
        nothingWasReplaced();
    }

    @Test
    void replace_shouldSaySo_whenNothingIsOffered() {
        clickIsInTime();

        click("Subclass 7 1 5");

        verify(player).tell(ServerText.NO_SUBCLASSES);
        nothingWasReplaced();
    }

    private void nothingWasReplaced() {
        subclasses.verifyNoInteractions();
        verify(player, never()).tell(ServerText.SUBCLASS_NOT_ADDED);
    }
}
