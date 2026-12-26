/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.PeaceZone;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.scripting.ScriptEngine;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.stereotype.Component;

final class UsedTypeRules {
    private UsedTypeRules() {}

    /** A new one for each caller: it remembers what the classes it is asked about use. */
    static ArchRule everyTypeHasAConsumer() {
        return classes()
                .should(new ArchCondition<>("have a consumer") {
                    private final Set<String> used = new HashSet<>();

                    @Override
                    public void init(Collection<JavaClass> all) {
                        all.forEach(user -> used.addAll(usedBy(user)));
                    }

                    @Override
                    public void check(JavaClass type, ConditionEvents events) {
                        if (type.isTopLevelClass() && !used.contains(type.getName()) && !isFoundByTheSystem(type)) {
                            events.add(SimpleConditionEvent.violated(
                                    type, type.getDescription() + " is used by no other production type"));
                        }
                    }
                })
                .as("every top-level production type is used by another one or found by the running system itself")
                .because("a type nobody uses is deleted, and its use by a test alone is none");
    }

    /** By kind, never by the name of a type. */
    private static boolean isFoundByTheSystem(JavaClass type) {
        return type.getSimpleName().equals("package-info")
                // The JVM, or ScriptEngine for a script of the old API.
                || hasMain(type)
                || type.isMetaAnnotatedWith(Component.class)
                || type.isAnnotatedWith(ConfigurationProperties.class)
                // Spring Boot when a start fails, through META-INF/spring.factories.
                || type.isAssignableTo(FailureAnalyzer.class)
                // ScriptLoader, by the scan of this package.
                || isLoadedByName(type, Script.class, name -> name.startsWith(ScriptEngine.SCRIPTS_PACKAGE + "."))
                // Spawn and MonsterRaceManager, by the type of an NPC in the datapack.
                || isLoadedByName(type, Npc.class, Monster.class.getPackageName()::equals)
                // ZoneManager, by the type of a zone in the datapack.
                || isLoadedByName(type, ZoneType.class, PeaceZone.class.getPackageName()::equals);
    }

    private static boolean hasMain(JavaClass type) {
        return type.tryGetMethod("main", String[].class)
                .filter(main -> main.getModifiers().contains(JavaModifier.STATIC))
                .isPresent();
    }

    private static boolean isLoadedByName(JavaClass type, Class<?> kind, Predicate<String> packages) {
        return type.isAssignableTo(kind)
                && packages.test(type.getPackageName())
                && !type.getModifiers().contains(JavaModifier.ABSTRACT);
    }

    private static Set<String> usedBy(JavaClass user) {
        final Set<String> names = namesInTheConstantPool(user);
        user.getDirectDependenciesFromSelf().stream()
                .map(Dependency::getTargetClass)
                .map(target -> topLevel(target.getName()))
                .forEach(names::add);
        names.remove(topLevel(user.getName()));
        return names;
    }

    /** ArchUnit does not see the use of a constant: the compiler copies its value and leaves the name of the class here. */
    private static Set<String> namesInTheConstantPool(JavaClass user) {
        final Set<String> names = new HashSet<>();
        try (InputStream file = user.getSource().orElseThrow().getUri().toURL().openStream()) {
            for (PoolEntry entry : ClassFile.of().parse(file.readAllBytes()).constantPool()) {
                if (entry instanceof ClassEntry named) {
                    names.add(topLevel(named.asInternalName().replace('/', '.')));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return names;
    }

    private static String topLevel(String name) {
        final int nested = name.indexOf('$');
        return nested < 0 ? name : name.substring(0, nested);
    }
}
