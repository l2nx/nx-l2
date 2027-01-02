/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class DispositionTest {
    private static final Pattern NPC_TYPE = Pattern.compile("<npc [^>]*type=\"(\\w+)\"");

    /** The types that fight or stand in a siege; an NPC of every other type loses no HP. */
    private static final Map<String, Disposition> FIGHTING = Map.ofEntries(
            Map.entry("Monster", Disposition.MONSTER),
            Map.entry("RaidBoss", Disposition.MONSTER),
            Map.entry("GrandBoss", Disposition.MONSTER),
            Map.entry("RiftInvader", Disposition.MONSTER),
            Map.entry("FestivalMonster", Disposition.MONSTER),
            Map.entry("FeedableBeast", Disposition.MONSTER),
            Map.entry("Chest", Disposition.MONSTER),
            Map.entry("EventMonster", Disposition.MONSTER),
            Map.entry("Block", Disposition.MONSTER),
            Map.entry("Guard", Disposition.GUARD),
            Map.entry("QuestGuard", Disposition.ESCORT),
            Map.entry("FriendlyMob", Disposition.FRIENDLY),
            Map.entry("Defender", Disposition.DEFENDER),
            Map.entry("FortCommander", Disposition.DEFENDER),
            Map.entry("ControlTower", Disposition.FEATURE),
            Map.entry("FlameTower", Disposition.FEATURE),
            Map.entry("TerritoryStructure", Disposition.MONSTER),
            Map.entry("TerritoryWard", Disposition.FEATURE));

    @Test
    void disposition_shouldBePeaceful_unlessTheTypeFights() throws Exception {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        final Map<String, Disposition> actual = new TreeMap<>();
        final Map<String, Disposition> expected = new TreeMap<>();
        for (String type : typesOfTheDatapack()) {
            final Constructor<?> constructor = constructorOf(type);
            if (constructor == null) {
                continue;
            }
            expected.put(type, FIGHTING.getOrDefault(type, Disposition.PEACEFUL));
            actual.put(type, WorldLoopExtension.callInPass(() -> disposition(constructor)));
        }

        assertThat(expected.keySet()).containsAll(FIGHTING.keySet());
        assertThat(actual).isEqualTo(expected);
    }

    private static Set<String> typesOfTheDatapack() throws IOException {
        final Set<String> types = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("data/stats/npcs"))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                final Matcher npc = NPC_TYPE.matcher(Files.readString(file));
                while (npc.find()) {
                    types.add(npc.group(1));
                }
            }
        }
        return types;
    }

    /** @return {@code null} for what is no NPC or is never spawned from its template alone: pets, servitors, decoys */
    private static Constructor<?> constructorOf(String type) throws ClassNotFoundException {
        final Class<?> kind = Class.forName("app.l2nx.highfive.entity.actor.instance." + type);
        if (!Npc.class.isAssignableFrom(kind)) {
            return null;
        }
        try {
            return kind.getConstructor(NpcTemplate.class);
        } catch (NoSuchMethodException _) {
            return null;
        }
    }

    private static Disposition disposition(Constructor<?> constructor) {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", 20_545, "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        try {
            return ((Npc) constructor.newInstance(template)).getDisposition();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(constructor.getDeclaringClass().getSimpleName(), e);
        }
    }
}
