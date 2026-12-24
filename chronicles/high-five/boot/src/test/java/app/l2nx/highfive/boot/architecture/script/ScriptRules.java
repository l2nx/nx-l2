/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.script;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.DamageEffect;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.ServerValue;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaCodeUnitAccess;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.JavaStaticInitializer;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.conditions.ArchConditions;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** What a script of the new API may do; a class nested in a script counts with it. */
final class ScriptRules {
    private static final String NETWORK = "app.l2nx.highfive.network..";
    /** To tell a player something changes nothing of the game. */
    private static final Pattern READS = Pattern.compile(
            "tell|(get|is|has|can|calculateDistance|calculateDirection)([A-Z0-9].*)?|equals|hashCode|toString");

    private static final List<Class<?>> GAME_STATE =
            List.of(WorldObject.class, Item.class, Party.class, Clan.class, Instance.class);

    /** To hold one of these is to be able to change it. */
    private static final List<Class<?>> CHANGEABLE =
            List.of(CreatureAI.class, ItemContainer.class, EffectList.class, Collection.class, Map.class);

    private static final Set<String> CHANGES = Set.of(
            "add",
            "addAll",
            "clear",
            "compute",
            "computeIfAbsent",
            "computeIfPresent",
            "merge",
            "put",
            "putAll",
            "putIfAbsent",
            "remove",
            "removeIf");

    private static final Set<String> BEFORE_THE_START = Set.of(
            JavaConstructor.CONSTRUCTOR_NAME, JavaStaticInitializer.STATIC_INITIALIZER_NAME, "load", "parseDocument");

    /** What is reached without a constructor argument. */
    private static final List<String> GLOBAL_STATE = List.of(
            "app.l2nx.highfive.cache",
            "app.l2nx.highfive.clock",
            "app.l2nx.highfive.data",
            "app.l2nx.highfive.geo",
            "app.l2nx.highfive.handler",
            "app.l2nx.highfive.managers",
            "app.l2nx.highfive.partition",
            "app.l2nx.highfive.repository",
            "app.l2nx.highfive.taskmanagers");

    /**
     * Calls to global state that no service offers yet; the list only shrinks. A call goes from here when its module
     * gets a service, which the scripts then take through their constructor.
     */
    static final Set<String> CALLS_WITHOUT_A_SERVICE = Set.of(
            "ClockBridge.gameMillis",
            "ClockBridge.random",
            "ClockBridge.wallMillis",
            "NpcData.getInstance",
            "NpcData.getTemplate",
            "World.findObject",
            "World.forFirstVisibleObjectInRange",
            "World.getPlayer",
            "ZoneManager.getInstance",
            "ZoneManager.getZoneById");

    private static final DescribedPredicate<JavaClass> BELONG_TO_A_SCRIPT =
            DescribedPredicate.describe("belong to a script", ScriptRules::belongsToAScript);

    /**
     * What is remembered of a fight, a run or a called NPC lives in the instance, on the NPC ({@code ScriptState},
     * {@code CalledNpc}) or on the player, and ends with them. In a field of the script it outlives them, and one for all
     * instances it disturbs the other groups. Also for the scripts of the old API.
     */
    static final ArchRule SCRIPTS_KEEP_NO_CHANGING_STATE = fields().that()
            .areDeclaredInClassesThat(DescribedPredicate.describe("are scripts", ScriptRules::isOldOrNewScript))
            .should(keepWhatTheConstructorGave())
            .because("a field of a script lives until the server restarts");

    /** The same through an object: a script that keeps a map of its rooms keeps what changes in a room. */
    static final ArchRule OBJECTS_OF_A_SCRIPT_KEEP_NO_CHANGING_STATE = fields().that()
            .areDeclaredInClassesThat(DescribedPredicate.describe(
                    "are objects a script holds in a field", ScriptRules::isHeldByItsScript))
            .should(keepWhatTheConstructorGave())
            .because("what a field of a script holds lives until the server restarts")
            .allowEmptyShould(true);

    /** The scripts of the old API are frozen by name: a converted one leaves the list. */
    static final ArchRule NO_NEW_SCRIPT_OF_THE_OLD_API = noClasses()
            .that()
            .resideInAPackage("app.l2nx.highfive.scripts..")
            .should()
            .beAssignableTo(Quest.class)
            .as(
                    "scripts implement the interface Script, those of the old API are converted and not joined by new ones");

    static final ArchRule STATIC_FIELDS_ARE_CONSTANTS = fields().that()
            .areDeclaredInClassesThat(BELONG_TO_A_SCRIPT)
            .and()
            .areStatic()
            .should()
            .beFinal()
            .because("state belongs to the character, a life, a reflection or the script object")
            .allowEmptyShould(true);

    static final ArchRule SCRIPTS_SEND_NO_PACKETS = noClasses()
            .that(BELONG_TO_A_SCRIPT)
            .should()
            .dependOnClassesThat()
            .resideInAPackage(NETWORK)
            .because("a script shows view events, each protocol encodes them")
            .allowEmptyShould(true);

    static final ArchRule SCRIPTS_ONLY_READ_GAME_STATE = classes()
            .that(BELONG_TO_A_SCRIPT)
            .should(onlyReadGameState())
            .because("an entity is read, a service changes it")
            .allowEmptyShould(true);

    static final ArchRule SCRIPTS_TAKE_SERVICES = classes()
            .that(BELONG_TO_A_SCRIPT)
            .should(callNoGlobalStateBut(CALLS_WITHOUT_A_SERVICE))
            .because("a constructor says what a script touches, and a test passes just that")
            .allowEmptyShould(true);

    /** Its parent is asked once whether the effector may still do damage. */
    static final ArchRule DAMAGE_IS_DONE_BY_A_DAMAGE_EFFECT = classes()
            .that()
            .areAssignableTo(AbstractEffect.class)
            .and(DescribedPredicate.describe(
                    "tell of damage",
                    effect -> effect.getMethodCallsFromSelf().stream()
                            .anyMatch(call -> "sendDamageMessage".equals(call.getName()))))
            .should()
            .beAssignableTo(DamageEffect.class);

    /** Made in the middle of a script, its name could come from anywhere, and no test would find it. */
    static final ArchRule STORED_VALUES_ARE_CONSTANTS = classes()
            .should(new ArchCondition<>("name a stored value in a static initializer only") {
                @Override
                public void check(JavaClass type, ConditionEvents events) {
                    type.getMethodCallsFromSelf().stream()
                            .filter(call -> (call.getTargetOwner().isEquivalentTo(CharacterValue.class)
                                            || call.getTargetOwner().isEquivalentTo(ServerValue.class))
                                    && call.getName().equals("named"))
                            .filter(call -> !call.getOrigin().getName().equals("<clinit>")
                                    && !call.getOrigin().getName().startsWith("lambda$static$"))
                            .forEach(call -> events.add(SimpleConditionEvent.violated(call, call.getDescription())));
                }
            });

    /** The state of an NPC, of a reflection or of a fight is an object of a class inside the script. */
    static final ArchRule STATE_REFERS_BY_HANDLE = fields().that()
            .areDeclaredInClassesThat(DescribedPredicate.describe(
                    "are state of a script", type -> belongsToAScript(type) && !type.isAssignableTo(Script.class)))
            .should(ArchConditions.not(haveATypeWithAWorldObject()))
            .because("a reference keeps a dismissed summon or a departed player in memory")
            .allowEmptyShould(true);

    private static final Set<String> TAKES = Set.of("takeItems", "take", "charge", "chargeAll");
    private static final Set<String> GIVES = Set.of("giveItems", "give", "grant");

    /**
     * Scripts that take something and hand something out by two calls: whoever does so has to think of the room in the bag alone. A trade is
     * {@code Items.exchange}; a script goes from here when it is converted, and the list only shrinks. A quest rewards whom it has to
     * reward, so quests are not among them.
     */
    static final Set<String> TAKE_AND_GIVE_BY_THEMSELVES = Set.of(
            "CastleChamberlain",
            "Chamber",
            "CharacterBirthday",
            "ClassMaster",
            "CrystalCaverns",
            "DarkElfChange1",
            "DarkElfChange2",
            "Dorian",
            "DwarfBlacksmithChange1",
            "DwarfBlacksmithChange2",
            "DwarfWarehouseChange1",
            "DwarfWarehouseChange2",
            "EchoCrystals",
            "ElfHumanClericChange2",
            "ElfHumanFighterChange1",
            "ElfHumanFighterChange2",
            "ElfHumanWizardChange1",
            "ElfHumanWizardChange2",
            "Falk",
            "FourSepulchers",
            "FreyaCelebration",
            "HealerTrainer",
            "HeavyMedal",
            "Hude",
            "Jude",
            "KamaelChange1",
            "KamaelChange2",
            "Kief",
            "L2Day",
            "Lekon",
            "LoveYourGatekeeper",
            "MasterOfEnchanting",
            "MercenaryCaptain",
            "Minigame",
            "MithrilMine",
            "NoblessMaster",
            "OrcChange1",
            "OrcChange2",
            "Rafforty",
            "RainbowSpringsChateau",
            "Rignos",
            "SSQDisciplesNecropolisPast",
            "SavingSanta",
            "SeerUgoros",
            "SeparatedSoul",
            "Servitors",
            "Seyo",
            "TerritoryManagers",
            "ToIVortex",
            "VarkaKetra");

    static Set<String> scriptsThatTakeAndGive(JavaClasses classes) {
        return classes.stream()
                .filter(type -> type.getPackageName().startsWith("app.l2nx.highfive.scripts.")
                        && !type.getPackageName().startsWith("app.l2nx.highfive.scripts.quests")
                        && !type.getPackageName().startsWith("app.l2nx.highfive.scripts.handlers"))
                .filter(type -> callsOnItems(type, TAKES) && callsOnItems(type, GIVES))
                .map(JavaClass::getSimpleName)
                .collect(Collectors.toSet());
    }

    private static boolean callsOnItems(JavaClass type, Set<String> names) {
        return type.getMethodCallsFromSelf().stream()
                .anyMatch(call -> names.contains(call.getName())
                        && (call.getTargetOwner().isAssignableTo(Items.class)
                                || call.getTargetOwner().isAssignableTo(Quest.class)));
    }

    private static final Set<String> ROLLS = Set.of("getRandom", "getRandomEntry", "nextInt");

    private ScriptRules() {}

    /**
     * Methods of a quest that look at the party and roll the dice. Who of a party gets what a kill gives is for
     * {@code PartyDraw} to say, so a new one has to be read before it comes on the list.
     */
    static final Set<String> QUEST_METHODS_WITH_A_PARTY_AND_A_ROLL = Set.of(
            // The chance of a drop, for a member already chosen or for each of them.
            "Q00246_PossessorOfAPreciousSoul3.onKill",
            // The data of the monster say whose crystal grows.
            "Q00350_EnhanceYourWeapon.levelSoulCrystals",
            // The reward of who talks to the NPC.
            "Q00454_CompletelyLost.onTalk");

    static Set<String> questMethodsWithAPartyAndARoll(JavaClasses classes) {
        return classes.stream()
                .filter(type -> type.getPackageName().startsWith("app.l2nx.highfive.scripts.quests"))
                .flatMap(type -> type.getCodeUnits().stream())
                .filter(method -> calls(method, call -> call.getTargetOwner().isEquivalentTo(Party.class))
                        && calls(method, call -> ROLLS.contains(call.getName())))
                .map(method -> method.getOwner().getSimpleName() + "." + method.getName())
                .collect(Collectors.toSet());
    }

    private static boolean calls(JavaCodeUnit method, Predicate<JavaMethodCall> wanted) {
        return method.getMethodCallsFromSelf().stream().anyMatch(wanted);
    }

    static Set<String> callsToGlobalState(JavaClasses classes) {
        return classes.stream()
                .filter(BELONG_TO_A_SCRIPT)
                .flatMap(script -> script.getCodeUnitAccessesFromSelf().stream())
                .filter(ScriptRules::reachesGlobalState)
                .map(ScriptRules::nameOf)
                .collect(Collectors.toSet());
    }

    private static ArchCondition<JavaClass> callNoGlobalStateBut(Set<String> allowed) {
        return new ArchCondition<>("call no global state but " + allowed) {
            @Override
            public void check(JavaClass script, ConditionEvents events) {
                for (JavaCodeUnitAccess<?> call : script.getCodeUnitAccessesFromSelf()) {
                    if (reachesGlobalState(call) && !allowed.contains(nameOf(call))) {
                        events.add(SimpleConditionEvent.violated(call, call.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean reachesGlobalState(JavaCodeUnitAccess<?> call) {
        final JavaClass owner = call.getTargetOwner();
        return owner.isEquivalentTo(World.class)
                || GLOBAL_STATE.stream().anyMatch(root -> (owner.getPackageName() + ".").startsWith(root + "."));
    }

    private static String nameOf(JavaCodeUnitAccess<?> call) {
        return call.getTargetOwner().getSimpleName() + "." + call.getName();
    }

    private static boolean belongsToAScript(JavaClass type) {
        return isScript(type)
                || type.getEnclosingClass().map(ScriptRules::belongsToAScript).orElse(false)
                // The helpers of a script lie beside it.
                || type.getPackage().getClasses().stream().anyMatch(ScriptRules::isScript);
    }

    private static boolean isOldOrNewScript(JavaClass type) {
        return isScript(type) || type.isAssignableTo(Quest.class);
    }

    /** A {@code ScriptState} and a {@code ReflectionScope} hold one object for each life, not one for the script. */
    private static boolean isHeldByItsScript(JavaClass type) {
        return type.getEnclosingClass()
                .filter(ScriptRules::isOldOrNewScript)
                .filter(script -> script.getFields().stream()
                        .filter(field -> !field.getRawType().isEquivalentTo(ScriptState.class)
                                && !field.getRawType().isEquivalentTo(ReflectionScope.class))
                        .anyMatch(field -> field.getAllInvolvedRawTypes().contains(type)))
                .isPresent();
    }

    private static boolean isScript(JavaClass type) {
        return type.isAssignableTo(Script.class) && !type.isInterface();
    }

    private static ArchCondition<JavaField> keepWhatTheConstructorGave() {
        return new ArchCondition<>("keep what the constructor gave them") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                if (isSetLater(field)) {
                    events.add(
                            SimpleConditionEvent.violated(field, field.getDescription() + " is set after the start"));
                } else if (isCollection(field.getRawType()) && isChangedLater(field)) {
                    events.add(SimpleConditionEvent.violated(
                            field, field.getDescription() + " is a collection that is changed after the start"));
                }
            }
        };
    }

    private static boolean isSetLater(JavaField field) {
        return field.getAccessesToSelf().stream()
                .anyMatch(access ->
                        (access.getAccessType() != JavaFieldAccess.AccessType.GET) && isAfterTheStart(access));
    }

    private static boolean isAfterTheStart(JavaFieldAccess access) {
        return !BEFORE_THE_START.contains(access.getOrigin().getName());
    }

    private static boolean isCollection(JavaClass type) {
        return type.isAssignableTo(Collection.class) || type.isAssignableTo(Map.class);
    }

    /** Read from the field and changed in the same line; what is loaded from the datapack is no state. */
    private static boolean isChangedLater(JavaField field) {
        return field.getAccessesToSelf().stream()
                .filter(ScriptRules::isAfterTheStart)
                .anyMatch(access -> access.getOrigin().getMethodCallsFromSelf().stream()
                        .anyMatch(call -> (call.getLineNumber() == access.getLineNumber())
                                && isCollection(call.getTargetOwner())
                                && CHANGES.contains(call.getName())));
    }

    private static ArchCondition<JavaField> haveATypeWithAWorldObject() {
        return new ArchCondition<>("have a type with a world object in it") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                final boolean refers = field.getAllInvolvedRawTypes().stream()
                        .anyMatch(type -> type.isAssignableTo(WorldObject.class));
                events.add(new SimpleConditionEvent(field, refers, field.getDescription()));
            }
        };
    }

    private static ArchCondition<JavaClass> onlyReadGameState() {
        return new ArchCondition<>("only read world objects, parties, clans and instances") {
            @Override
            public void check(JavaClass script, ConditionEvents events) {
                for (JavaAccess<?> access : script.getAccessesFromSelf()) {
                    if (isAny(access.getTargetOwner(), GAME_STATE) && !isRead(access)) {
                        events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean isRead(JavaAccess<?> access) {
        if (access instanceof JavaCodeUnitAccess<?> call) {
            final JavaClass returned = call.getTarget().getRawReturnType();
            return READS.matcher(call.getName()).matches() && !returned.isArray() && !isAny(returned, CHANGEABLE);
        }

        // A constant such as Npc.INTERACTION_DISTANCE is compiled into the script and seen here only when it is an
        // object.
        return access instanceof JavaFieldAccess field
                && field.getTarget()
                        .resolveMember()
                        .map(target -> target.getModifiers().contains(JavaModifier.STATIC)
                                && target.getModifiers().contains(JavaModifier.FINAL))
                        .orElse(false);
    }

    private static boolean isAny(JavaClass type, List<Class<?>> types) {
        return types.stream().anyMatch(type::isAssignableTo);
    }
}
