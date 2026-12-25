/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clan.ClanLeadership;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.pvp.Karma;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class AdminValueArchitectureTest {
    /** Whose every call moves something. */
    private static final Set<String> MOVERS = Set.of(
            ItemTransfers.class.getName(),
            Items.class.getName(),
            LearnedSkills.class.getName(),
            LostExp.class.getName(),
            Fame.class.getName(),
            ClanLeadership.class.getName());

    /** Of a player, a pet, an item, a clan or a residence. */
    private static final Set<String> SETTERS = Set.of(
            "addExp",
            "addExpAndSp",
            "addLevel",
            "addReputationScore",
            "addSp",
            "removeExp",
            "removeExpAndSp",
            "removeOwner",
            "setAugmentation",
            "setElementAttr",
            "setEnchantLevel",
            "setExp",
            "setGamePoints",
            "setHero",
            "setLevel",
            "setNoble",
            "setOwner",
            "setSp",
            "takeReputationScore");

    /** Of the classes that hold a value for a player and are asked for it as well. */
    private static final Map<String, Set<String>> SETTERS_OF_HOLDERS = Map.of(
            Karma.class.getName(), Set.of("set"),
            PremiumManager.class.getName(), Set.of("addPremiumTime", "removePremiumStatus"),
            PcCafePoints.class.getName(), Set.of("set"));

    /** Sees what a handler calls itself. The scenes of the server ask for a mark or a reason for every single command. */
    @ArchTest
    static final ArchRule commandsThatMoveValues = classes()
            .that()
            .areAssignableTo(IAdminCommandHandler.class)
            .and(DescribedPredicate.<JavaClass>describe(
                    "call something that gives or takes values",
                    type -> type.getMethodCallsFromSelf().stream().anyMatch(AdminValueArchitectureTest::movesValues)))
            .should(new ArchCondition<>("name those commands in valueCommands()") {
                @Override
                public void check(JavaClass type, ConditionEvents events) {
                    events.add(new SimpleConditionEvent(
                            type,
                            type.tryGetMethod("valueCommands").isPresent(),
                            type.getName() + " names no command that gives or takes values"));
                }
            })
            .because("what a game master gives or takes is always written down");

    private static boolean movesValues(JavaMethodCall call) {
        final String owner = call.getTargetOwner().getName();
        return MOVERS.contains(owner)
                || (isOfTheGame(owner) && SETTERS.contains(call.getName()))
                || SETTERS_OF_HOLDERS.getOrDefault(owner, Set.of()).contains(call.getName());
    }

    private static boolean isOfTheGame(String owner) {
        return owner.startsWith("app.l2nx.highfive.entity.") || owner.startsWith("app.l2nx.highfive.mechanics.siege.");
    }

    /** A method that has moved to another class or has another name would leave the rule without a word. */
    @ArchTest
    static void namedMethods_shouldBeWhereTheRuleLooksForThem(JavaClasses classes) {
        final Set<String> missing = new TreeSet<>(SETTERS);
        SETTERS_OF_HOLDERS.forEach((owner, setters) -> setters.forEach(setter -> missing.add(owner + "." + setter)));
        for (JavaClass type : classes) {
            for (JavaMethod method : type.getMethods()) {
                missing.remove(method.getOwner().getName() + "." + method.getName());
                if (isOfTheGame(type.getName())) {
                    missing.remove(method.getName());
                }
            }
        }

        assertThat(missing).as("what the rule names and nobody has").isEmpty();
    }

    @Test
    void commandsThatMoveValues_shouldFail_forOneThatIsNotMarked() {
        assertThat(commandsThatMoveValues
                        .evaluate(new ClassFileImporter().importClasses(Unmarked.class))
                        .hasViolation())
                .isTrue();
    }

    private static final class Unmarked implements IAdminCommandHandler {
        @Override
        public boolean onCommand(String command, Player player) {
            player.setGamePoints(1);
            return true;
        }

        @Override
        public String[] getCommandList() {
            return new String[] {"admin_unmarked"};
        }
    }
}
