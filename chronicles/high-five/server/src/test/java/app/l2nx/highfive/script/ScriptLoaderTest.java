/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripting.ScriptEngine;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptLoaderTest {
    private static final int NPC = 30_001;
    private static final int NO_NPC = 1;

    private final Scripts scripts =
            new Scripts(new ScriptGuard(new SimpleMeterRegistry()), ScriptEventsFixture.events());
    private final ScriptLoader loader = new ScriptLoader(new DefaultListableBeanFactory(), scripts);
    private MockedStatic<NpcData> npcs;
    private MockedStatic<HtmCache> pages;
    private MockedStatic<ScriptEngine> engine;

    @BeforeEach
    void setUp() {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", NPC, "baseHpMax", 1_000)));
        final NpcData knownNpcs = mock(NpcData.class);
        when(knownNpcs.getTemplate(NPC)).thenReturn(template);
        npcs = mockStatic(NpcData.class);
        npcs.when(NpcData::getInstance).thenReturn(knownNpcs);
        final HtmCache noPages = mock(HtmCache.class);
        when(noPages.getHtm(any(), anyString())).thenReturn(null);
        pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(noPages);
        final ScriptEngine folders = mock(ScriptEngine.class);
        engine = mockStatic(ScriptEngine.class);
        engine.when(ScriptEngine::getInstance).thenReturn(folders);
    }

    @AfterEach
    void closeStatics() {
        engine.close();
        pages.close();
        npcs.close();
    }

    @Test
    void load_shouldRegisterTheScriptUnderItsName() {
        load(Map.of(), Fine.class);

        final boolean owned = WorldLoopExtension.callInPass(() -> scripts.owns("Fine"));

        assertThat(owned).isTrue();
    }

    @Test
    void load_shouldFailWithEveryMistake_whenSeveralScriptsAreBroken() {
        final Throwable thrown = catchThrowable(() -> load(
                Map.of("TakenByAnOldOne", "scripts.TakenByAnOldOne"),
                NamesNoNpc.class,
                NamesNoPage.class,
                RegistersALinkTwice.class,
                FailsToRegister.class,
                TakenByAnOldOne.class));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(NamesNoNpc.class.getName() + ": no NPC " + NO_NPC)
                .hasMessageContaining(NamesNoPage.class.getName() + ": no page missing.htm")
                .hasMessageContaining(RegistersALinkTwice.class.getName() + ": two handlers for the link \"enter\"")
                .hasMessageContaining(FailsToRegister.class.getName() + ": IllegalArgumentException: broken")
                .hasMessageContaining(TakenByAnOldOne.class.getName()
                        + ": the name TakenByAnOldOne belongs to scripts.TakenByAnOldOne");
    }

    @Test
    void load_shouldNameBothClasses_whenTwoScriptsShareAName() {
        final Throwable thrown = catchThrowable(() -> load(Map.of(), Fine.class, CalledFine.class));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(
                        CalledFine.class.getName() + ": the name Fine belongs to " + Fine.class.getName());
    }

    @Test
    void start_shouldNameBothClasses_whenTwoScriptsAnswerTheFirstTalkOfAnNpc() {
        load(Map.of(), AnswersTheFirstTalk.class, AnswersItToo.class);

        final Throwable thrown = catchThrowable(() -> WorldLoopExtension.runInPass(loader::start));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(AnswersTheFirstTalk.class.getName())
                .hasMessageContaining(AnswersItToo.class.getName());
    }

    private void load(Map<String, String> takenNames, Class<?>... classes) {
        final List<String> names = Arrays.stream(classes).map(Class::getName).toList();
        WorldLoopExtension.runInPass(() -> loader.load(names, takenNames));
    }

    static final class Fine implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(NPC).link("enter", _ -> {});
        }
    }

    static final class CalledFine implements Script {
        @Override
        public String name() {
            return "Fine";
        }

        @Override
        public void register(ScriptRegistration on) {}
    }

    static final class AnswersTheFirstTalk implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(NPC).firstTalk(_ -> {});
        }
    }

    static final class AnswersItToo implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(NPC).firstTalk(_ -> {});
        }
    }

    static final class NamesNoNpc implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(NO_NPC).talk(_ -> {});
        }
    }

    static final class NamesNoPage implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.requirePage("missing.htm");
        }
    }

    static final class RegistersALinkTwice implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(NPC).link("enter", _ -> {});
            on.npc(NPC).link("enter", _ -> {});
        }
    }

    static final class FailsToRegister implements Script {
        @Override
        public void register(ScriptRegistration on) {
            throw new IllegalArgumentException("broken");
        }
    }

    static final class TakenByAnOldOne implements Script {
        @Override
        public void register(ScriptRegistration on) {}
    }
}
