/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnitAccess;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** A text for a player is a {@code TextKey}, so that the player reads it in the own language. */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class ServerTextArchitectureTest {
    /** Texts for GMs outside their commands, and three places whose words come from the datapack or a quest; it may only fall. */
    private static final int ENGLISH_TEXTS = 43;

    private static final String TEXT = String.class.getName();

    @ArchTest
    static void sendMessage_shouldBeForGmsOnly(JavaClasses classes) {
        assertThat(classes.stream()
                        .filter(type -> !type.getPackageName().contains(".commands.admin"))
                        .flatMap(type -> type.getMethodCallsFromSelf().stream())
                        .filter(ServerTextArchitectureTest::isEnglishText)
                        .map(JavaMethodCall::getDescription)
                        .toList())
                .hasSizeLessThanOrEqualTo(ENGLISH_TEXTS);
    }

    private static boolean isEnglishText(JavaMethodCall call) {
        return call.getName().equals("sendMessage")
                && call.getTargetOwner().isAssignableTo(Creature.class)
                && (call.getTarget().getRawParameterTypes().size() == 1);
    }

    private enum Reason {
        /** Hands the words on: whoever calls it is on the list, or has a key. */
        CARRIES,
        /** Written by the owner of the server in its settings, or by a game master. */
        OWN_WORDS,
        /** For game masters only. */
        STAFF,
        /** Written in the datapack or in a quest (#715). */
        CONTENT,
        /** No words: a number, a sign. */
        NO_WORDS
    }

    // Names: the scripts are only on the runtime classpath of this module.
    private static final Map<Reason, Set<String>> PLAIN_LINES = Map.of(
            Reason.CARRIES,
            Set.of(
                    "chat.ChatService",
                    "chat.view.ScreenLineShown",
                    "chat.view.ScreenTextShown",
                    "chat.view.ServerLineShown",
                    "entity.World",
                    "entity.actor.Npc"),
            Reason.OWN_WORDS,
            Set.of(
                    "data.sql.AnnouncementsTable",
                    "death.Death",
                    "entity.actor.PlayerWorldEntry",
                    "managers.RebirthManager",
                    "mechanics.announce.AutoAnnouncement",
                    "scripts.handlers.chat.commands.admin.AdminAnnouncements",
                    "scripts.handlers.chat.commands.admin.AdminTargetSay",
                    "scripts.handlers.chat.commands.voiced.AutoPlay",
                    "scripts.handlers.chat.commands.voiced.OfflinePlay"),
            Reason.STAFF,
            Set.of(
                    "cache.HtmCache",
                    "entity.actor.Player",
                    "managers.CaptchaManager",
                    "managers.PetitionManager",
                    "petition.command.CancelPetitionHandler"),
            Reason.CONTENT,
            Set.of(
                    "entity.WorldObject",
                    "managers.WalkingManager",
                    "mechanics.script.LongTimeEvent",
                    "scripts.quests.AbstractSagaQuest",
                    "scripts.custom.FactionSystem.FactionSystem",
                    "scripts.conquerablehalls.RainbowSpringsChateau.RainbowSpringsChateau"),
            Reason.NO_WORDS,
            Set.of(
                    "scripts.ai.areas.PrimevalIsle.PrimevalIsle",
                    "scripts.custom.events.CaptureTheFlag.CtF",
                    "scripts.custom.events.Deathmatch.Deathmatch",
                    "scripts.custom.events.TeamVsTeam.TvT"));

    /** What an NPC says, a line under a name, an announcement, a line on the screen: a key, or a string of the client. */
    @ArchTest
    static void linesOfTheServer_shouldBeKeys(JavaClasses classes) {
        final Set<String> found = classes.stream()
                .filter(type ->
                        type.getCodeUnitAccessesFromSelf().stream().anyMatch(ServerTextArchitectureTest::isPlainLine))
                .map(type -> type.getName().split("\\$")[0].substring("app.l2nx.highfive.".length()))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(found)
                .isEqualTo(PLAIN_LINES.values().stream()
                        .flatMap(Set::stream)
                        .collect(Collectors.toCollection(TreeSet::new)));
    }

    private static boolean isPlainLine(JavaCodeUnitAccess<?> call) {
        final JavaClass owner = call.getTargetOwner();
        final List<String> parameters = call.getTarget().getRawParameterTypes().stream()
                .map(JavaClass::getName)
                .toList();
        return switch (call.getName()) {
            case "broadcastToAllOnlinePlayers", "broadcastToAllOnlinePlayersOnScreen" ->
                owner.isEquivalentTo(World.class) && parameters.getFirst().equals(TEXT);
            case "ofServer" -> owner.isEquivalentTo(ChatMessage.class);
            case "notice" -> owner.isEquivalentTo(ChatService.class);
            case "say" -> owner.isAssignableTo(Npc.class) && parameters.equals(List.of(ChatType.class.getName(), TEXT));
            case "of" ->
                owner.isEquivalentTo(ScreenLineShown.class)
                        && parameters.getFirst().equals(TEXT);
            case "<init>" -> owner.isEquivalentTo(NpcLine.Text.class);
            default -> false;
        };
    }
}
