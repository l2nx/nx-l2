/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.time;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchRule;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** The disk is read while the world loads, and never while it runs: everybody would wait for it. */
public final class FileReadRules {
    private static final Set<String> FILE_TYPES = Set.of(
            "java.io.FileInputStream",
            "java.io.FileOutputStream",
            "java.io.FileReader",
            "java.io.FileWriter",
            "java.io.RandomAccessFile",
            "java.nio.file.Files",
            "java.nio.channels.FileChannel",
            "javax.xml.parsers.DocumentBuilder");

    /** The questions to a {@code File} that go to the disk. */
    private static final Pattern FILE_QUESTION =
            Pattern.compile("exists|isFile|isDirectory|list|listFiles|length|canRead|lastModified|delete|mkdirs?");

    private static final String XML_READER = "app.l2nx.highfive.data.xml.IXmlReader";
    private static final Pattern XML_READ = Pattern.compile("parse(File|Xml|Directory|DatapackFile|DatapackDirectory)");
    private static final String RELOAD = "app.l2nx.highfive.reload.Reload";
    private static final String START = "app.l2nx.highfive.WorldLoader";
    /** Steps of a load: who begins one is checked in its place. */
    private static final Pattern STEP = Pattern.compile("<clinit>|parse.*|isValidXmlFile");
    /**
     * Such a name is no pass: a load called while the world runs reads on the loop. {@code onActivate} is the load of a
     * script, which {@code ScriptManager} begins once, at the start.
     */
    private static final Pattern LOAD = Pattern.compile("(re)?load.*|init|onActivate");

    /** Classes, or their methods as {@code Class#method}, that read or write a file while the world runs. */
    static final Map<String, String> WHILE_THE_WORLD_RUNS = Map.of(
            "app.l2nx.highfive.config.ServerConfig#saveHexid",
            "once, when the login server has registered a new game server",
            "app.l2nx.highfive.managers.ZoneBuildManager#buildZone",
            "a game master saves a zone, in the background",
            "app.l2nx.highfive.geo.TileSaves#save",
            "a game master saves geodata, in the background");

    static final ArchRule NO_FILE_WHILE_THE_WORLD_RUNS =
            noFileWhileTheWorldRuns("app.l2nx.highfive", WHILE_THE_WORLD_RUNS);

    /** Whoever parses by itself forgets the schema, or what to do with a broken file. */
    static final ArchRule ONLY_THE_READER_PARSES_XML = noClasses()
            .that()
            .resideInAPackage("app.l2nx.highfive..")
            .and()
            .doNotHaveFullyQualifiedName(XML_READER)
            .should()
            .dependOnClassesThat()
            .resideInAPackage("javax.xml.parsers..")
            .because("a broken file of the datapack stops the start, with the file and the line");

    private FileReadRules() {}

    /**
     * A constructor counts as part of the load: the data of a singleton is read in it, and {@code WorldLoader} makes
     * every one of them, which the boot test checks ({@link #singletonsReadingAFile}). So does {@code Reload.read}, which
     * runs in the background. A {@code load} method and one that is not public count as what calls them; a {@code parse}
     * method is a step of the load, and who begins one is checked in its place.
     */
    static ArchRule noFileWhileTheWorldRuns(String gamePackage, Map<String, String> exceptions) {
        return noClasses()
                .that()
                .resideInAPackage(gamePackage + "..")
                .should()
                .callCodeUnitWhere(DescribedPredicate.describe(
                        "reach a file outside the load",
                        call -> reachesAFile(call) && !isPartOfTheLoad(call.getOrigin(), exceptions, new HashSet<>())))
                .because("the whole world waits for the disk")
                .allowEmptyShould(true);
    }

    /**
     * The singletons that read a file as they are made: the rule takes that for the load, which is true only when the
     * load has made them.
     */
    public static List<String> singletonsReadingAFile(JavaClasses game) {
        return game.stream()
                .filter(type -> type.tryGetMethod("getInstance").isPresent())
                .filter(type -> type.getConstructors().stream()
                        .anyMatch(constructor -> readsAFile(constructor, new HashSet<>())))
                .map(JavaClass::getName)
                .sorted()
                .toList();
    }

    private static boolean readsAFile(JavaCodeUnit unit, Set<JavaCodeUnit> seen) {
        return seen.add(unit)
                && unit.getCallsFromSelf().stream()
                        .anyMatch(call -> reachesAFile(call)
                                || (isOwnOrItsHelper(unit.getOwner(), call.getTargetOwner())
                                        && call.getTarget()
                                                .resolveMember()
                                                .filter(JavaCodeUnit.class::isInstance)
                                                .map(JavaCodeUnit.class::cast)
                                                .filter(called -> readsAFile(called, seen))
                                                .isPresent()));
    }

    /** A table leaves the reading to a reader of its package. */
    private static boolean isOwnOrItsHelper(JavaClass type, JavaClass called) {
        return called.equals(type)
                || (called.getPackageName().equals(type.getPackageName())
                        && !called.getModifiers().contains(JavaModifier.PUBLIC));
    }

    private static boolean reachesAFile(JavaCall<?> call) {
        final JavaClass owner = call.getTargetOwner();
        return FILE_TYPES.contains(owner.getName())
                || (owner.getName().equals("java.io.File")
                        && FILE_QUESTION.matcher(call.getName()).matches())
                || (owner.isAssignableTo(XML_READER)
                        && XML_READ.matcher(call.getName()).matches());
    }

    private static boolean isPartOfTheLoad(JavaCodeUnit unit, Map<String, String> exceptions, Set<JavaCodeUnit> seen) {
        final String type = unit.getOwner().getName();
        if ((unit instanceof JavaConstructor)
                || STEP.matcher(unit.getName()).matches()
                || type.equals(XML_READER)
                || type.equals(START)
                || (unit.getName().equals("read") && unit.getOwner().isAssignableTo(RELOAD))
                || exceptions.containsKey(type)
                || exceptions.containsKey(type + "#" + unit.getName())) {
            return true;
        }
        final boolean load = LOAD.matcher(unit.getName()).matches();
        if (!load && unit.getModifiers().contains(JavaModifier.PUBLIC)) {
            return false;
        }
        // One that calls itself is judged by its other callers.
        if (!seen.add(unit)) {
            return true;
        }
        final Set<? extends JavaAccess<?>> accesses = unit.getAccessesToSelf();
        // A load nobody calls by its class is called through the interface of the readers, by one of their steps.
        return (load || !accesses.isEmpty())
                && accesses.stream().allMatch(access -> isPartOfTheLoad(access.getOrigin(), exceptions, seen));
    }
}
