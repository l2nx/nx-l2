/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.boot.integration.recording.Circumstances.Residence;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.script.Quest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What the source of a quest names. A value the script only computes is not found.
 *
 * @param steps every step there can be, when the script hands one on or computes it
 * @param others the quests it asks about
 * @param events the links and timers of an old script; a rewritten one registers its links
 * @param party {@code null} when it never looks at a party
 * @param variables what it keeps in numbers besides the step and the memo state; often another script sets them
 * @param ranks what a player has to be for it
 * @param clanLevels around each level it asks a clan for
 * @param residences what the clan of a player has to hold for it
 * @param seedStages the stages of the Seed of Infinity it asks for
 * @param items what it asks a player for, by a number or a constant; many of them are not among its quest items
 */
@Builder(toBuilder = true)
record QuestSources(
        SortedSet<Integer> steps,
        SortedSet<Integer> memoStates,
        SortedSet<Integer> levels,
        SortedSet<PlayerClass> classes,
        SortedSet<String> others,
        SortedSet<Integer> items,
        SortedSet<Integer> skills,
        SortedSet<String> events,
        SortedSet<String> variables,
        SortedSet<Rank> ranks,
        SortedSet<Integer> clanLevels,
        SortedSet<Residence> residences,
        SortedSet<Integer> seedStages,
        PartyMoves party) {
    private static final String QUESTS = "app/l2nx/highfive/scripts/quests";
    // What several quests have in common lies beside them, and is no quest.
    private static final Pattern SHARED_PART =
            Pattern.compile("import app\\.l2nx\\.highfive\\.scripts\\.quests\\.((?:\\w+\\.)*?(?!Q\\d)[A-Z]\\w*)[.;]");
    private static final Pattern ASKS_FOR_PARTY = Pattern.compile("\\bgetParty\\(");
    private static final Pattern CHOOSES_MEMBER =
            Pattern.compile("\\b(?:getRandomPartyMember(?:State)?|executeForEachPlayer|PartyDraw\\.draw"
                    + "|byRandomMember(?:WithKillerLots)?|byEvery(?:Raid)?Member)\\(");
    // Also a call this class has never heard of.
    private static final Pattern NAMES_PARTY =
            Pattern.compile("\\bimport [\\w.]+\\.Party\\w*;|\\b(?!Q\\d)\\w*Party\\w*\\(");
    private static final Pattern MOVES_ITEMS =
            Pattern.compile("\\b(?:give|take|reward|collect)(?:All)?(?:Items?|Adena)\\w*\\("
                    + "|\\bitems\\.(?:give|take|reward|collect|exchange)\\w*\\(");
    private static final List<Pattern> STEPS = List.of(
            Pattern.compile("\\b(?:setCond|isCond)\\(\\s*(\\d+)"),
            Pattern.compile("\\bgetCond\\(\\)\\s*[=!<>]=?\\s*(\\d+)"),
            Pattern.compile("\\b(?:set|setInternal)\\(\\s*\"cond\"\\s*,\\s*\"?(\\d+)"));
    // Of a rewritten script: constants, several in one call.
    private static final Pattern REGISTERED_STEPS =
            Pattern.compile("\\b(?:atStep|isAtStep|advanceTo)\\(\\s*([^()]+)\\)");
    // More do not fit the quest list of the client.
    private static final int LAST_STEP = 31;
    private static final List<Pattern> MEMO_STATES = List.of(
            Pattern.compile("\\b(?:setMemoState|isMemoState)\\(\\s*(\\d+)\\s*\\)"),
            Pattern.compile("\\bgetMemoState\\(\\)\\s*[=!<>]=?\\s*(\\d+)"));
    private static final Pattern SWITCH_OF_STEPS = Pattern.compile("\\bswitch \\(\\w+\\.getCond\\(\\)\\) \\{");
    private static final Pattern SWITCH_OF_MEMO_STATES =
            Pattern.compile("\\bswitch \\(\\w+\\.getMemoState\\(\\)\\) \\{");
    private static final Pattern CASE = Pattern.compile("\\bcase (\\d+)\\s*:");
    private static final Pattern VARIABLE =
            Pattern.compile("\\b(?:getInt|QuestCounter\\.named)\\(\\s*\"(?!cond\"|memoState)(\\w+)\"");
    private static final Pattern ASKS_FOR_NOBLE = Pattern.compile("\\bisNoble\\(");
    private static final Pattern ASKS_FOR_CLAN_LEADER = Pattern.compile("\\bisClanLeader\\(");
    private static final Pattern CLAN_LEVEL =
            Pattern.compile("\\b(?:getClan\\(\\)|clan)\\.getLevel\\(\\)\\s*[=!<>]=?\\s*(\\w+)");
    private static final Pattern ASKS_FOR_FORT = Pattern.compile("\\bgetFortId\\(");
    private static final Pattern ASKS_FOR_CASTLE = Pattern.compile("\\bgetCastleId\\(");
    private static final Pattern SEED_STAGE = Pattern.compile("\\bgetCurrentStage\\(\\)\\s*[=!<>]=?\\s*(\\d+)");
    private static final List<Pattern> LEVELS = List.of(
            Pattern.compile("\\b\\w*(?:LEVEL|LVL|LV)\\w*\\s*=\\s*(\\d+)"),
            Pattern.compile("\\bminLevel\\((\\d+)\\)"),
            Pattern.compile("\\b(?:getLevel\\(\\)|level)\\s*[=!<>]=?\\s*(\\d+)"));
    private static final List<Pattern> EVENTS = List.of(
            Pattern.compile("\\bcase\\s+\"([^\"]+)\""),
            Pattern.compile("\\bevent\\.equals(?:IgnoreCase)?\\(\\s*\"([^\"]+)\""),
            Pattern.compile("\"([^\"]+)\"\\.equals(?:IgnoreCase)?\\(\\s*event\\s*\\)"));
    private static final List<Pattern> ASKS_FOR_ITEMS = List.of(
            Pattern.compile("\\b(?:hasQuestItems|hasAtLeastOneQuestItem|hasItem"
                    + "|hasAllItems|getQuestItemsCount|takeItems|takeItem|takeAllItems"
                    + "|items\\.(?:hasAll|takeAll))\\(\\s*[\\w.()]+\\s*,([^;{]*)"),
            // What follows the item is a count.
            Pattern.compile("\\bitems\\.(?:has|owns|count|take)\\(\\s*[\\w.()]+\\s*,([^;{,)]*)"));
    private static final List<Pattern> ASKS_FOR_SKILL = List.of(
            Pattern.compile("\\b(?:skill(?:\\(\\))?|lastSkillOf\\(\\w+\\))\\.getId\\(\\)\\s*[=!]=\\s*(\\w+)"),
            Pattern.compile("\\b([A-Z_]+)\\.contains\\((?:\\w+\\.)?skill(?:\\(\\))?\\.getId\\(\\)\\)"));
    private static final Pattern NAME_OR_NUMBER = Pattern.compile("\\b(?:[A-Z][A-Z0-9_]+|\\d{2,5})\\b");
    private static final Pattern NUMBER = Pattern.compile("\\d+");
    private static final Pattern CLASS = Pattern.compile("\\bPlayerClass\\.([A-Z_]+)\\b");
    private static final Pattern OTHER_QUEST = Pattern.compile("\\b(Q\\d{5}_\\w+)\\.class\\b");
    // The fields of a saga quest, which its superclass reads.
    private static final Pattern CLASS_BEFORE = Pattern.compile("\\bprevClass\\s*=\\s*new int\\[]\\s*\\{([^}]*)}");
    private static final Pattern SAGA_ITEMS = Pattern.compile("\\bitems\\s*=\\s*new int\\[]\\s*\\{([^}]*)}");
    private static final Pattern ASKS_FOR_CLASS =
            Pattern.compile("\\bRace\\.|\\bCategoryType\\.|\\bisMageClass\\(|\\bgetPlayerClass\\(");

    /** A rewritten script is no {@link Quest}: the one the old code finds under its name is empty. */
    static boolean isRewritten(Quest quest) {
        return quest.getClass() == Quest.class;
    }

    /** Whether a script gives or takes anything. */
    static boolean moveItems(Quest quest, Path sources) {
        return textsOf(quest, sources)
                .anyMatch(text -> MOVES_ITEMS.matcher(text).find());
    }

    /** Whether the script has to do with a party, and nothing here tells how: it would be played alone and look unchanged. */
    static boolean hidesParty(Quest quest, Path sources) {
        return (partyOf(quest, sources) == null)
                && textsOf(quest, sources)
                        .anyMatch(text -> NAMES_PARTY.matcher(text).find());
    }

    static QuestSources read(Quest quest, Path sources) {
        final QuestSources found = QuestSources.builder()
                .steps(new TreeSet<>())
                .memoStates(new TreeSet<>())
                .levels(new TreeSet<>())
                .classes(new TreeSet<>())
                .others(new TreeSet<>())
                .items(new TreeSet<>())
                .skills(new TreeSet<>())
                .events(new TreeSet<>())
                .variables(new TreeSet<>())
                .ranks(new TreeSet<>())
                .clanLevels(new TreeSet<>())
                .residences(new TreeSet<>())
                .seedStages(new TreeSet<>())
                .build();
        // The first step is set by QuestState.startQuest, which names no number.
        found.steps.add(1);
        textsOf(quest, sources).forEach(found::add);
        found.others.remove(quest.getName());
        return found.toBuilder().party(partyOf(quest, sources)).build();
    }

    private static PartyMoves partyOf(Quest quest, Path sources) {
        final String source = textsOf(quest, sources).collect(Collectors.joining());
        if (ASKS_FOR_PARTY.matcher(source).find()) {
            return PartyMoves.ALL;
        }
        return CHOOSES_MEMBER.matcher(source).find() ? PartyMoves.KILLS : null;
    }

    /** A saga quest has its steps and events in its superclass. */
    private static Stream<String> textsOf(Quest quest, Path sources) {
        if (isRewritten(quest)) {
            final Path quests = sources.resolve(QUESTS);
            final List<String> own = textsIn(quests.resolve(quest.getName()));
            return Stream.concat(
                    own.stream(),
                    own.stream()
                            .flatMap(text -> matches(SHARED_PART, text))
                            .distinct()
                            .map(part -> text(quests.resolve(part.replace('.', '/') + ".java"))));
        }
        return Stream.<Class<?>>iterate(quest.getClass(), type -> type != Quest.class, Class::getSuperclass)
                .map(type -> sources.resolve(type.getName().replace('.', '/') + ".java"))
                .filter(Files::exists)
                .map(QuestSources::text);
    }

    private void add(String source) {
        Stream.of(numbers(STEPS, source), casesOf(SWITCH_OF_STEPS, source), registeredSteps(source))
                .flatMap(steps -> steps)
                .filter(step -> (step > 0) && (step <= LAST_STEP))
                .forEach(steps::add);
        Stream.concat(numbers(MEMO_STATES, source), casesOf(SWITCH_OF_MEMO_STATES, source))
                .forEach(memoStates::add);
        matches(VARIABLE, source).forEach(variables::add);
        if (ASKS_FOR_NOBLE.matcher(source).find()) {
            ranks.add(Rank.NOBLE);
        }
        if (ASKS_FOR_CLAN_LEADER.matcher(source).find()) {
            ranks.add(Rank.CLAN_LEADER);
        }
        matches(CLAN_LEVEL, source)
                .flatMap(limit -> numbersOf(limit, source))
                .flatMap(limit -> Stream.of(limit - 1, limit, limit + 1))
                .filter(level -> (level > 0) && (level != QuestCharacter.CLAN_LEVEL))
                .forEach(clanLevels::add);
        if (ASKS_FOR_FORT.matcher(source).find()) {
            residences.add(Residence.FORT);
        }
        if (ASKS_FOR_CASTLE.matcher(source).find()) {
            residences.add(Residence.CASTLE);
        }
        matches(SEED_STAGE, source).map(Integer::valueOf).forEach(seedStages::add);
        // Around the limit, so a limit that moved by one shows.
        numbers(LEVELS, source)
                .flatMap(limit -> Stream.of(limit - 1, limit, limit + 1))
                .filter(level -> (level > 0) && (level < QuestStart.HIGHEST_LEVEL))
                .forEach(levels::add);
        EVENTS.forEach(pattern -> matches(pattern, source).forEach(events::add));
        ASKS_FOR_ITEMS.stream()
                .flatMap(pattern -> matches(pattern, source))
                .flatMap(asked -> NAME_OR_NUMBER.matcher(asked).results().map(MatchResult::group))
                .distinct()
                .flatMap(name -> numbersOf(name, source))
                .filter(QuestSources::isItem)
                .forEach(items::add);
        ASKS_FOR_SKILL.stream()
                .flatMap(pattern -> matches(pattern, source))
                .flatMap(name -> skillsOf(name, source))
                .forEach(skills::add);
        matches(CLASS, source)
                .flatMap(name -> Arrays.stream(PlayerClass.values())
                        .filter(playerClass -> playerClass.name().equals(name)))
                .forEach(classes::add);
        numbersIn(CLASS_BEFORE, source).map(PlayerClass::getPlayerClass).forEach(classes::add);
        numbersIn(SAGA_ITEMS, source).filter(QuestSources::isItem).forEach(items::add);
        matches(OTHER_QUEST, source).forEach(others::add);
        if (ASKS_FOR_CLASS.matcher(source).find()) {
            addOneOfEachKind();
        }
    }

    private static Stream<Integer> registeredSteps(String source) {
        return matches(REGISTERED_STEPS, source)
                .flatMap(steps -> Arrays.stream(steps.split(",")))
                .map(String::trim)
                .flatMap(step -> {
                    final List<Integer> numbers = numbersOf(step, source).toList();
                    // One that is handed on or computed: the plan would leave it out, and nobody would see it.
                    return numbers.isEmpty()
                            ? IntStream.rangeClosed(1, LAST_STEP).boxed()
                            : numbers.stream();
                });
    }

    /** Not those of a switch within it, which is about something else. */
    private static Stream<Integer> casesOf(Pattern start, String source) {
        return start.matcher(source).results().flatMap(found -> {
            final StringBuilder outermost = new StringBuilder();
            int depth = 1;
            for (int i = found.end(); (depth > 0) && (i < source.length()); i++) {
                final char next = source.charAt(i);
                if (next == '{') {
                    depth++;
                } else if (next == '}') {
                    depth--;
                } else if (depth == 1) {
                    outermost.append(next);
                }
            }
            return matches(CASE, outermost.toString()).map(Integer::valueOf);
        });
    }

    private static Stream<Integer> numbersIn(Pattern array, String source) {
        return matches(array, source)
                .flatMap(numbers -> Arrays.stream(numbers.split(",")))
                .map(String::trim)
                .map(Integer::decode);
    }

    /** Of a constant that is a number, an {@code ItemHolder} or an array of numbers. */
    private static Stream<Integer> numbersOf(String nameOrNumber, String source) {
        if (Character.isDigit(nameOrNumber.charAt(0))) {
            return Stream.of(Integer.valueOf(nameOrNumber));
        }
        final Matcher constant = Pattern.compile("\\b" + nameOrNumber
                        + "\\s*=\\s*(?:(\\d+)\\s*;|new ItemHolder\\(\\s*(\\d+)|(?:new int\\[]\\s*)?\\{([\\d\\s,]+)})")
                .matcher(source);
        return constant.find()
                ? IntStream.rangeClosed(1, 3)
                        .mapToObj(constant::group)
                        .filter(Objects::nonNull)
                        .flatMap(value -> NUMBER.matcher(value).results().map(MatchResult::group))
                        .map(Integer::valueOf)
                : Stream.empty();
    }

    /** Of a number, a constant, or a list of constants. */
    private static Stream<Integer> skillsOf(String nameOrNumber, String source) {
        final Matcher list = Pattern.compile(
                        "\\b" + nameOrNumber + "\\s*=\\s*(?:Arrays\\.asList|List\\.of|Set\\.of)\\(([^)]*)\\)")
                .matcher(source);
        return list.find()
                ? NAME_OR_NUMBER.matcher(list.group(1)).results().flatMap(name -> numbersOf(name.group(), source))
                : numbersOf(nameOrNumber, source);
    }

    /** A count that stands beside an item is mostly none. Adena every character has anyway. */
    private static boolean isItem(int number) {
        return (number != Inventory.ADENA_ID) && (ItemData.getInstance().getTemplate(number) != null);
    }

    private void addOneOfEachKind() {
        final Set<ClassKind> kinds = new HashSet<>();
        for (PlayerClass playerClass : PlayerClass.values()) {
            // Values without a race are not playable.
            if ((playerClass.getRace() != null) && kinds.add(ClassKind.of(playerClass))) {
                classes.add(playerClass);
            }
        }
    }

    private static Stream<Integer> numbers(List<Pattern> patterns, String source) {
        return patterns.stream().flatMap(pattern -> matches(pattern, source)).map(Integer::valueOf);
    }

    private static Stream<String> matches(Pattern pattern, String source) {
        return pattern.matcher(source).results().map(match -> match.group(1));
    }

    /** A quest may keep a part of its script beside it. */
    private static List<String> textsIn(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.toString().endsWith(".java"))
                    .sorted()
                    .map(QuestSources::text)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String text(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Builder(toBuilder = true)
    private record ClassKind(Object race, boolean mage, int level) {
        static ClassKind of(PlayerClass playerClass) {
            return builder()
                    .race(playerClass.getRace())
                    .mage(playerClass.isMage())
                    .level(playerClass.level())
                    .build();
        }
    }
}
