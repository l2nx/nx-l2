/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.items;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.handlers.EffectMasterHandler;
import app.l2nx.highfive.scripts.handlers.skill.effects.GiveRecommendation;
import app.l2nx.highfive.scripts.handlers.skill.effects.GiveSp;
import app.l2nx.highfive.scripts.handlers.skill.effects.OpenChest;
import app.l2nx.highfive.scripts.handlers.skill.effects.Restoration;
import app.l2nx.highfive.scripts.handlers.skill.effects.RestorationRandom;
import app.l2nx.highfive.scripts.handlers.skill.effects.VitalityPointUp;
import app.l2nx.highfive.util.DocumentSkill;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Isolated;

/**
 * An item that casts a skill costs that item. Else it pays for ever: because nothing takes it, or because its skill takes another, cheaper
 * one. A failure names the item: its skill has to take that very item or none, which leaves it to the handler.
 */
// The items are loaded into a static singleton, by a static setting.
@Isolated
@ExtendWith(WorldLoopExtension.class)
class ItemsThatPayTest {
    private static final Set<Class<?>> PAYING = Set.of(
            Restoration.class,
            RestorationRandom.class,
            GiveSp.class,
            VitalityPointUp.class,
            GiveRecommendation.class,
            OpenChest.class);
    private static final Set<String> CASTING_HANDLERS = Set.of("ItemSkills", "Elixir", "SummonItems");
    private static final Duration LONG_WAIT = Duration.ofHours(1);

    /** The Key of Enigma stays, as it takes the locked report it opens (120). */
    private static final int KEY_OF_ENIGMA = 8060;

    /**
     * The data give them the skill of another item, and their own is not known. They do only what that other item does alone, and it is
     * the one that is used up, so nobody gains by them.
     */
    private static final Set<Integer> CASTING_FOR_ANOTHER = Set.of(
            KEY_OF_ENIGMA,
            9714, // Key of the Evil Eye, a Gate Key: Darkness
            9715, // Giant Key, a Gate Key: Destruction
            13128, // Phoenix Feather, a Scroll of Escape
            13555, // Combined Transformation Scroll, a Forgotten Scroll - Spirit of the Unicorn
            13793, // Kratei's Cube Name Hiding Scroll, a Transformation Scroll: Onyx Beast
            13880); // Variant Drake Wing Horns, a Bait for Drakes

    private static final Map<Long, Skill> SKILLS = new HashMap<>();
    private static List<ItemTemplate> casting;
    private static ChangedSetting<?> datapack;

    @BeforeAll
    static void loadTheDatapack() {
        datapack = ChangedSetting.of(GameSettings.DATAPACK);
        WorldLoopExtension.runInPass(() -> {
            new ItemData().load();
            EffectMasterHandler.main(new String[0]);
            // Parsing a skill records its enchant routes, which have a place only while the routes are loaded.
            EnchantSkillGroupsData.getInstance().loadRoutes(ItemsThatPayTest::loadSkills);
            casting = Arrays.stream(ItemData.getInstance().getAllItems())
                    .filter(ItemsThatPayTest::casts)
                    .toList();
        });
    }

    @AfterAll
    static void restore() {
        datapack.close();
    }

    @Test
    void everyItemThatPays_shouldBeUsedUpOrMakeThePlayerWait() {
        final List<ItemTemplate> paying = casting.stream()
                // A herb works as it is picked up and never lies in the bag.
                .filter(item ->
                        !item.hasExImmediateEffect() && skillsOf(item).stream().anyMatch(ItemsThatPayTest::pays))
                .toList();

        assertThat(paying).hasSizeGreaterThan(500);
        assertThat(paying)
                .filteredOn(item -> item.getId() != KEY_OF_ENIGMA)
                .filteredOn(item -> !isUsedUp(item) && !hasLongWait(item))
                .extracting(ItemsThatPayTest::name)
                .isEmpty();
    }

    @Test
    void noItem_shouldCastAtTheCostOfAnother() {
        assertThat(casting)
                .filteredOn(item -> skillsOf(item).stream()
                        .anyMatch(
                                skill -> (skill.getItemConsumeId() > 0) && (skill.getItemConsumeId() != item.getId())))
                .extracting(ItemTemplate::getId)
                .containsExactlyInAnyOrderElementsOf(CASTING_FOR_ANOTHER);
    }

    private static boolean casts(ItemTemplate item) {
        return (item instanceof EtcItem etcItem)
                && item.hasSkills()
                && (etcItem.getHandlerName() != null)
                && CASTING_HANDLERS.contains(etcItem.getHandlerName());
    }

    private static String name(ItemTemplate item) {
        return item.getId() + " " + item.getName();
    }

    /** Those that neither pay nor take an item may be missing. */
    private static List<Skill> skillsOf(ItemTemplate item) {
        return Arrays.stream(item.getSkills())
                .map(skill -> SKILLS.get(key(skill.getSkillId(), skill.getSkillLevel())))
                .filter(Objects::nonNull)
                .toList();
    }

    private static boolean isUsedUp(ItemTemplate item) {
        final List<Skill> skills = skillsOf(item);
        return ItemSkillsTemplate.isTakenHere(item, skills)
                || skills.stream()
                        .anyMatch(skill ->
                                (skill.getItemConsumeId() == item.getId()) && (skill.getItemConsumeCount() > 0));
    }

    private static boolean hasLongWait(ItemTemplate item) {
        return (item.getReuseDelay() >= LONG_WAIT.toMillis())
                || skillsOf(item).stream()
                        .filter(ItemsThatPayTest::pays)
                        .allMatch(skill -> skill.getReuseDelay() >= LONG_WAIT.toMillis());
    }

    private static boolean pays(Skill skill) {
        return Arrays.stream(EffectScope.values())
                .map(skill::getEffects)
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .map(AbstractEffect::getClass)
                .anyMatch(PAYING::contains);
    }

    private static void loadSkills() {
        try (Stream<Path> files = Files.walk(Path.of("data/stats/skills"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                if (isOfInterest(Files.readString(file))) {
                    final DocumentSkill skills = new DocumentSkill(file.toFile());
                    skills.parse();
                    skills.getSkills().forEach(skill -> SKILLS.put(key(skill.getId(), skill.getLevel()), skill));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean isOfInterest(String skills) {
        return skills.contains("<itemConsumeId>")
                || PAYING.stream().anyMatch(effect -> skills.contains("\"" + effect.getSimpleName() + "\""));
    }

    private static long key(int skillId, int level) {
        return skillId * 1_000L + level;
    }
}
