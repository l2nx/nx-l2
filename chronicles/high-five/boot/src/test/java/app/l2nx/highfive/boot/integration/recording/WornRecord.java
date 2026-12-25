/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.mechanics.options.OptionSkillHolder;
import app.l2nx.highfive.mechanics.options.SkillTriggers;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.skill.Cooldowns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * What putting on and taking off does to a character. A line is the step, what changed (skills, stats, worn items and
 * the game time at which a skill is ready again) and the opcodes of the packets its client got, in order.
 */
public final class WornRecord {
    private static final String HERO = "hero";
    private static final String STATUS_UPDATE = "18";
    // Longer than any packet waits for its turn.
    private static final Duration UNTIL_THE_CLIENT_KNOWS = Duration.ofMillis(300);
    // The server takes a faster answer for a program.
    private static final Duration ENCHANTING = Duration.ofMillis(2_100);
    private static final int SCROLLS = 30;

    private final RecordedFight fight;
    private Player hero;
    private final Function<Player, Map<String, Double>> stats;
    private long began;
    private final List<String> lines = new ArrayList<>();
    private SortedMap<String, String> now;

    WornRecord(RecordedFight fight, Function<Player, Map<String, Double>> stats, PlayerClass playerClass, int level) {
        this.fight = fight;
        this.stats = stats;
        fight.act(() -> {
            hero = fight.player(HERO, playerClass, level, 1);
            // From here on the client is told of every change.
            hero.getInventory().showFirst();
            began = ClockBridge.gameMillis();
        });
        waitFor(UNTIL_THE_CLIENT_KNOWS);
    }

    List<String> lines() {
        return lines;
    }

    /** An item of the character: outside a pass only its numbers may be read. */
    record Given(int template, int handle, Item item) {}

    Given give(int template) {
        return give(template, 1, 0);
    }

    Given give(int template, long count, int enchant) {
        final Given[] given = new Given[1];
        fight.act(() -> {
            final Item item = fight.give(hero, template, count);
            if (enchant > 0) {
                item.setEnchantLevel(enchant);
            }
            given[0] = new Given(template, item.getObjectId(), item);
        });
        waitFor(UNTIL_THE_CLIENT_KNOWS);
        return given[0];
    }

    /** Until then the server checks neither a cloak nor what else asks for a player in the world. */
    void enterWorld() {
        fight.act(hero::setEnteredWorld);
    }

    void receive(int template) {
        step("receive " + template, () -> fight.give(hero, template, 1));
    }

    void lose(int template) {
        step("lose " + template, () -> ItemTransfers.take(ItemProcessType.NONE, hero, template, 1, null));
    }

    /** After a login, which reads the items anew. */
    Given held(int template) {
        final Given[] held = new Given[1];
        fight.act(() -> {
            final Item item = hero.getInventory().getItemByItemId(template);
            held[0] = new Given(template, item.getObjectId(), item);
        });
        return held[0];
    }

    boolean isWorn(Given given) {
        return ask(() -> given.item().isEquipped());
    }

    private boolean ask(BooleanSupplier question) {
        final boolean[] answer = new boolean[1];
        fight.act(() -> answer[0] = question.getAsBoolean());
        return answer[0];
    }

    /** As a click on the item does: puts it on, or takes it off when it is worn. */
    void use(String what, Given given) {
        step(what, () -> hero.useEquippableItem(given.item(), false));
    }

    /**
     * A blessed scroll on the worn item, as often as it takes to end at {@code to}: one level more, or 0 when the scroll
     * fails. Each time the item is put on at {@code from}, so what luck did before leaves no trace.
     */
    void enchant(Given given, int from, int to, int blessedScroll) {
        final Given scrolls = give(blessedScroll, SCROLLS, 0);
        for (int i = 0; i < SCROLLS; i++) {
            fight.act(() -> {
                if (given.item().isEquipped()) {
                    hero.useEquippableItem(given.item(), false);
                }
                given.item().setEnchantLevel(from);
                hero.useEquippableItem(given.item(), false);
            });
            waitFor(UNTIL_THE_CLIENT_KNOWS);
            fight.send(HERO, "19" + RecordedFight.hex(scrolls.handle()) + "00000000");
            fight.send(HERO, "d04c00" + RecordedFight.hex(given.handle()));
            fight.play(ENCHANTING);
            step(
                    "enchant " + given.template() + " from " + from + " to " + to,
                    () -> fight.sendNow(HERO, "5f" + RecordedFight.hex(given.handle()) + "00000000"));
            if (ask(() -> given.item().getEnchantLevel() == to)) {
                return;
            }
            lines.removeLast();
        }
        throw new IllegalStateException("The scroll has never done that");
    }

    void loginAgain(Function<Player, Supplier<Player>> saved) {
        step("login again", () -> hero = fight.reenter(HERO, saved));
    }

    /** No delay runs any more, and the time is counted from here. */
    void startAnew() {
        fight.act(() -> {
            Cooldowns.endOfSkills(hero);
            began = ClockBridge.gameMillis();
        });
        now = look();
    }

    /** Something else that happens to the character. */
    void happens(String what, Consumer<Player> change) {
        step(what, () -> change.accept(hero));
    }

    void waitFor(Duration time) {
        fight.play(time);
        now = look();
    }

    void destroy(Given given) {
        fight.act(() -> ItemTransfers.take(
                ItemProcessType.NONE, hero, given.item(), given.item().getCount(), null));
        waitFor(UNTIL_THE_CLIENT_KNOWS);
    }

    void step(String what, Runnable change) {
        lines.add(what + " | " + after(change));
    }

    /** @return what has changed and the packets of it */
    private String after(Runnable change) {
        final SortedMap<String, String> before = now;
        final String packets = fight.packetsOf(HERO, change, UNTIL_THE_CLIENT_KNOWS).stream()
                // The regeneration sends it beside every change.
                .filter(opcode -> !opcode.equals(STATUS_UPDATE))
                .collect(Collectors.joining(" "));
        now = look();
        return difference(before, now) + " | " + packets;
    }

    String onAndOff(Given given) {
        final SortedMap<String, String> before = now;
        final Runnable use = () -> hero.useEquippableItem(given.item(), false);
        final String on = after(use);
        if (!isWorn(given)) {
            return on + " | not worn";
        }
        final String off = after(use);
        return on + " | " + (now.equals(before) ? "back" + off.substring(off.indexOf(" | ")) : off);
    }

    private SortedMap<String, String> look() {
        final SortedMap<String, String> seen = new TreeMap<>();
        fight.act(() -> {
            stats.apply(hero).forEach((name, value) -> seen.put(name, String.format(Locale.ROOT, "%.6g", value)));
            for (Skill skill : hero.getAllSkills()) {
                seen.put("skill " + skill.getId(), String.valueOf(skill.getLevel()));
                final long left = Cooldowns.leftMillis(hero, skill);
                if (left > 0) {
                    seen.put("ready " + skill.getId(), String.valueOf(ClockBridge.gameMillis() + left - began));
                }
            }
            for (byte element = Elementals.FIRE; element <= Elementals.DARK; element++) {
                final String name = Elementals.getElementName(element);
                noteUnlessZero(seen, "attack " + name, hero.getAttackElementValue(element));
                noteUnlessZero(seen, "defence " + name, hero.getDefenseElementValue(element));
            }
            triggers().forEach(trigger -> seen.put("trigger " + trigger.skill().getId(), "yes"));
            for (int slot = 0; slot < Inventory.PAPERDOLL_TOTALSLOTS; slot++) {
                final Item worn = hero.getInventory().getPaperdollItem(slot);
                if (worn != null) {
                    seen.put("slot " + slot, worn.getId() + "+" + worn.getEnchantLevel());
                }
            }
        });
        return seen;
    }

    private static void noteUnlessZero(Map<String, String> seen, String name, int value) {
        if (value != 0) {
            seen.put(name, String.valueOf(value));
        }
    }

    // Nothing in the game asks for them but the hit that casts them.
    @SuppressWarnings("unchecked")
    private List<OptionSkillHolder> triggers() {
        final Object worn = ((ComponentKey<?>) ReflectionTestUtils.getField(SkillTriggers.class, "WORN")).get(hero);
        return worn == null ? List.of() : (List<OptionSkillHolder>) ReflectionTestUtils.getField(worn, "triggers");
    }

    private static String difference(SortedMap<String, String> before, SortedMap<String, String> after) {
        final List<String> changes = new ArrayList<>();
        final SortedMap<String, String> all = new TreeMap<>(before);
        all.putAll(after);
        for (String name : all.keySet()) {
            final String old = before.get(name);
            final String fresh = after.get(name);
            if (old == null) {
                changes.add("+" + name + "=" + fresh);
            } else if (fresh == null) {
                changes.add("-" + name + "=" + old);
            } else if (!old.equals(fresh)) {
                changes.add(name + "=" + old + ">" + fresh);
            }
        }
        return changes.isEmpty() ? "nothing" : String.join(", ", changes);
    }
}
