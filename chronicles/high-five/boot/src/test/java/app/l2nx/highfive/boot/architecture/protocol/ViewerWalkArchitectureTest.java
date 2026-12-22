/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A walk over the viewers that sends one packet by hand serializes it for each of them. A class joins the list only
 * when what it sends differs per viewer or it hands the walk to {@code ServerPacket.sendTo} or
 * {@code Audience.emit}.
 */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class ViewerWalkArchitectureTest {
    // Names: the scripts are only on the runtime classpath of this module.
    private static final Set<String> WALK_THE_VIEWERS = Set.of(
            "app.l2nx.highfive.entity.World",
            "app.l2nx.highfive.entity.WorldObject",
            "app.l2nx.highfive.entity.actor.Npc",
            "app.l2nx.highfive.entity.actor.Summon",
            "app.l2nx.highfive.entity.actor.instance.Door",
            "app.l2nx.highfive.network.protocol.p267.P267StatePackets",
            // Every viewer gets an answer of its own.
            "app.l2nx.highfive.replication.RelationUpdates",
            // When a crowd is over: only those who missed a change of the appearance get it.
            "app.l2nx.highfive.replication.system.CrowdReplication",
            "app.l2nx.highfive.scripts.handlers.chat.commands.admin.AdminTargetSay");

    @ArchTest
    static final ArchRule viewerWalks = noClasses()
            .that()
            .haveNameNotMatching(WALK_THE_VIEWERS.stream().map(Pattern::quote).collect(Collectors.joining("|")))
            .should()
            .accessTargetWhere(JavaAccess.Predicates.target(name("forEachViewer")))
            .as("only listed classes walk the viewers of an object");
}
