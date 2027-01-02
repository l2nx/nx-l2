/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.event.StartableEvent;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import org.junit.jupiter.api.BeforeEach;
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
@ResourceLock("GameSettings.DATAPACK")
class AdminEventsTest {
    private final EventStarts starts = new EventStarts();
    private final Player gameMaster = mock(Player.class);
    private final Party party = new Party();

    private final class Party implements Script, StartableEvent {
        private boolean running;
        private String order;

        @Override
        public void register(ScriptRegistration on) {
            starts.define(on, this);
        }

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public void begin() {
            running = true;
        }

        @Override
        public void cancel() {
            running = false;
        }

        @Override
        public String obey(Player gameMaster, String order) {
            this.order = order;
            return null;
        }
    }

    @BeforeEach
    void register() {
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(party));
    }

    private void command(String command) {
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(Player.class), anyString())).thenReturn("<html>%LIST%</html>");
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class)) {
                cache.when(HtmCache::getInstance).thenReturn(pages);
                new AdminEvents().onCommand(command, gameMaster);
            }
        });
    }

    @Test
    void start_shouldBeginTheEvent_andSayWhyNot() {
        command("admin_event_start Party");
        assertThat(party.running).isTrue();
        verify(gameMaster).sendSysMessage("Event Party started.");

        command("admin_event_start Party");

        verify(gameMaster).sendSysMessage("Event Party is already started!");
        verify(gameMaster).sendSysMessage("There is problem starting Party event.");
    }

    @Test
    void stop_shouldEndTheEvent_andSayWhenItDoesNotRun() {
        command("admin_event_stop Party");
        verify(gameMaster).sendSysMessage("There is problem with stoping Party event.");
        party.running = true;

        command("admin_event_stop Party");

        assertThat(party.running).isFalse();
        verify(gameMaster).sendSysMessage("Event Party stopped.");
    }

    @Test
    void bypass_shouldHandTheOrderOn() {
        command("admin_event_bypass Party skill6202");

        assertThat(party.order).isEqualTo("skill6202");
        command("admin_event_bypass Party");
        assertThat(party.order).isNull();
    }

    @Test
    void unknownName_shouldBeTold() {
        command("admin_event_start Ball");
        command("admin_event_stop Ball");
        command("admin_event_bypass Ball");

        verify(gameMaster).sendSysMessage("There is no event Ball.");
        verify(gameMaster).sendSysMessage("There is problem with stoping Ball event.");
    }

    @Test
    void missingName_shouldBeAskedFor() {
        command("admin_event_start");
        command("admin_event_stop");

        verify(gameMaster).sendSysMessage("Usage: //event_start <eventname>");
        verify(gameMaster).sendSysMessage("Usage: //event_stop <eventname>");
    }

    @Test
    void menu_shouldNameEveryEvent_andItsButtonsShouldWork() {
        command("admin_event_start_menu Party");

        assertThat(party.running).isTrue();
        final ArgumentCaptor<HtmlDialog> menu = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(gameMaster).showHtml(menu.capture());
        assertThat(menu.getValue().getHtml()).contains("admin_event_start_menu Party", "admin_event_stop_menu Party");

        command("admin_event_stop_menu Party");
        assertThat(party.running).isFalse();
    }
}
