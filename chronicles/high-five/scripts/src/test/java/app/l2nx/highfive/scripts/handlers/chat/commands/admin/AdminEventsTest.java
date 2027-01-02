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
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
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
    private final Event oldEvent = mock(Event.class);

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
        when(oldEvent.getName()).thenReturn("OldEvent");
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(party));
    }

    private void command(String command) {
        final ScriptManager scripts = mock(ScriptManager.class);
        when(scripts.getScript("OldEvent")).thenReturn(oldEvent);
        when(scripts.getScripts()).thenReturn(Map.of("OldEvent", oldEvent, "Quest", mock(Quest.class)));
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(Player.class), anyString())).thenReturn("<html>%LIST%</html>");
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<ScriptManager> manager = mockStatic(ScriptManager.class);
                    MockedStatic<HtmCache> cache = mockStatic(HtmCache.class)) {
                manager.when(ScriptManager::getInstance).thenReturn(scripts);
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
    void commands_shouldReachAnOldScript() {
        when(oldEvent.eventStart(gameMaster)).thenReturn(true);
        when(oldEvent.eventStop()).thenReturn(true);

        command("admin_event_start OldEvent");
        command("admin_event_stop OldEvent");
        command("admin_event_bypass OldEvent tele0");

        verify(gameMaster).sendSysMessage("Event OldEvent started.");
        verify(gameMaster).sendSysMessage("Event OldEvent stopped.");
        verify(oldEvent).eventBypass(gameMaster, "tele0");
    }

    @Test
    void menu_shouldNameEveryEvent_andItsButtonsShouldWork() {
        command("admin_event_start_menu Party");

        assertThat(party.running).isTrue();
        final ArgumentCaptor<HtmlDialog> menu = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(gameMaster).showHtml(menu.capture());
        assertThat(menu.getValue().getHtml())
                .contains(
                        "admin_event_start_menu Party",
                        "admin_event_stop_menu Party",
                        "admin_event_start_menu OldEvent",
                        "admin_event_stop_menu OldEvent");

        command("admin_event_stop_menu Party");
        assertThat(party.running).isFalse();
    }
}
