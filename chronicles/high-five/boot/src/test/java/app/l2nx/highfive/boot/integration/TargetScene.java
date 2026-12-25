/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Artefact;
import app.l2nx.highfive.entity.actor.instance.Chest;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.casting.PressedSkills;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Friends and enemies at fixed places around three casters, and whom a skill of each target type picks among them. The
 * casters look to the east, so a larger x is in front of them.
 */
final class TargetScene implements AutoCloseable {
    private static final int LEVEL = 60;
    private static final int WARRIOR = 0;
    private static final int PET_CLAN_MONSTER = 16_019;
    private static final int OTHER_MONSTER = 13_034;
    private static final int CHEST = 13_036;
    private static final int FOLK = 100;
    private static final int ARTEFACT = 35_063;
    private static final int SERVITOR = 14_737;
    /** The outer gate of Gludio. */
    private static final int GATE = 19_210_001;

    private static final int CAST_RANGE = 600;
    private static final int AFFECT_RANGE = 400;
    private static final int OUT_OF_RANGE = 1_000;
    private static final int CENTRE = 199;
    private static final int DUEL = 1;

    private final Map<String, Damageable> objects = new LinkedHashMap<>();
    private final Player caster = player("caster", 0);

    /** No two are equally far from where a skill is aimed: the last place of its limit would go to either of them. */
    TargetScene() {
        final Player mate = player("mate", 100);
        final Player farMate = player("farMate", OUT_OF_RANGE);
        final Player clanMate = player("clanMate", -150);
        final Player deadClanMate = player("deadClanMate", 120);
        final Player channelMate = player("channelMate", -90);
        player("peaceful", 199);
        PvpFlag.set(player("flagged", -201), 1);
        Karma.set(player("chaotic", 250), 100);
        player("deadStranger", -130).vitals().setDead(true);
        deadClanMate.vitals().setDead(true);

        final Party party = new Party(caster, PartyDistributionType.FINDERS_KEEPERS);
        caster.setParty(party);
        join(party, mate);
        join(party, farMate);
        final Party other = new Party(channelMate, PartyDistributionType.FINDERS_KEEPERS);
        channelMate.setParty(other);
        new CommandChannel(caster).addParty(other);

        final Clan clan = new Clan(caster.getObjectId(), EntityIds.next(), "Targets");
        List.of(caster, clanMate, deadClanMate).forEach(member -> clan.addClanMember(member, 0));

        servitor("servitor", caster, 42);
        servitor("mateServitor", mate, 60);
        npc("monster", new Monster(template(PET_CLAN_MONSTER)), 302);
        npc("monsterBehind", new Monster(template(OTHER_MONSTER)), -310);
        npc("monsterOfItsClan", new Monster(template(PET_CLAN_MONSTER)), 340);
        npc("farMonster", new Monster(template(OTHER_MONSTER)), -OUT_OF_RANGE);
        npc("deadMonster", new Monster(template(OTHER_MONSTER)), 180).vitals().setDead(true);
        npc("folk", new Folk(template(FOLK)), 81);
        npc("chest", new Chest(template(CHEST)), 70);
        npc("artefact", new Artefact(template(ARTEFACT)), 90);
        place("gate", new Door(new DoorTemplate(DoorData.getInstance().getDoorTemplate(GATE))), 220);
        PressedSkills.aimAt(caster, new Location(CENTRE, 1, 0));
    }

    private static void join(Party party, Player member) {
        party.addPartyMember(member);
        member.setParty(party);
    }

    private static NpcTemplate template(int id) {
        return NpcData.getInstance().getTemplate(id);
    }

    private Player player(String name, int x) {
        return place(name, StatScenario.player(PlayerClass.getPlayerClass(WARRIOR), LEVEL), x);
    }

    private void servitor(String name, Player owner, int x) {
        final Servitor servitor = new Servitor(template(SERVITOR), owner);
        owner.setPet(servitor);
        place(name, servitor, x);
    }

    private Creature npc(String name, Creature npc, int x) {
        return place(name, npc, x);
    }

    private <T extends Damageable> T place(String name, T object, int x) {
        object.setHeading(0);
        object.spawnMe(x, 1, 0);
        objects.put(name, object);
        return object;
    }

    /**
     * For each caster and kind of skill a line: whom each selected target leads to. The olympiad and the duel have only the
     * lines that differ from those of a common fight.
     */
    List<String> record() {
        final List<String> common = recordAll();
        final List<String> lines = new ArrayList<>(common);
        inOlympiad(true);
        recordAll().stream().filter(line -> !common.contains(line)).forEach(line -> lines.add("olympiad, " + line));
        inOlympiad(false);
        inDuel(true);
        recordAll().stream().filter(line -> !common.contains(line)).forEach(line -> lines.add("duel, " + line));
        inDuel(false);
        return lines;
    }

    private void inOlympiad(boolean in) {
        final Map<String, Integer> sides = Map.of("caster", 1, "mate", 1, "clanMate", 2);
        sides.forEach((name, side) -> {
            final Player player = ((Player) objects.get(name));
            if (in) {
                OlympiadMatches.enterArena(player, 1, side, 0);
                OlympiadMatches.begin(player);
            } else {
                OlympiadMatches.leave(player);
            }
        });
    }

    private void inDuel(boolean in) {
        List.of("caster", "mate", "flagged").forEach(name -> {
            final Player player = (Player) objects.get(name);
            if (in) {
                Duels.begin(player, DUEL);
            } else {
                Duels.end(player, DUEL);
            }
        });
    }

    private List<String> recordAll() {
        final List<String> lines = new ArrayList<>();
        for (TargetType type : TargetType.values()) {
            for (String by : List.of("caster", "servitor", "monster")) {
                for (int effectPoint : new int[] {100, -100}) {
                    for (int castRange :
                            type.name().contains("AREA") ? new int[] {CAST_RANGE, -1} : new int[] {CAST_RANGE}) {
                        lines.add(line(type, by, effectPoint, castRange, 0, false));
                        lines.add(line(type, by, effectPoint, castRange, 2, false));
                        lines.add(line(type, by, effectPoint, castRange, 0, true));
                    }
                }
            }
        }
        return lines;
    }

    private String line(TargetType type, String by, int effectPoint, int castRange, int limit, boolean onlyFirst) {
        final Skill skill = skill(type, effectPoint, castRange, limit);
        final Creature castBy = (Creature) objects.get(by);
        final Map<String, List<String>> selectedByResult = new LinkedHashMap<>();
        final List<String> selected = new ArrayList<>(objects.keySet());
        selected.addFirst("nobody");
        for (String name : selected) {
            final Damageable target = objects.get(name);
            castBy.setHeading(0);
            castBy.setTarget(target);
            final String picked = skill.getTargetList(castBy, onlyFirst, target).stream()
                    .map(this::nameOf)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(" "));
            selectedByResult.computeIfAbsent(picked, _ -> new ArrayList<>()).add(name);
        }
        castBy.setTarget(null);

        return "%s by %s, %s, range %d, limit %d%s | %s"
                .formatted(
                        type,
                        by,
                        effectPoint > 0 ? "good" : "bad",
                        castRange,
                        limit,
                        onlyFirst ? ", first" : "",
                        selectedByResult.size() == 1
                                ? "any -> ["
                                        + selectedByResult.keySet().iterator().next() + "]"
                                : selectedByResult.entrySet().stream()
                                        .map(entry ->
                                                String.join(" ", entry.getValue()) + " -> [" + entry.getKey() + "]")
                                        .collect(Collectors.joining("; ")));
    }

    // What the datapack spawned near the scene is left out: it is not of the scene.
    private String nameOf(WorldObject object) {
        return objects.entrySet().stream()
                .filter(entry -> entry.getValue() == object)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    private static Skill skill(TargetType type, int effectPoint, int castRange, int limit) {
        final Map<String, Object> values = new HashMap<>();
        values.put("skill_id", 1);
        values.put("level", 1);
        values.put("operateType", "A1");
        values.put("targetType", type.name());
        values.put("effectPoint", effectPoint);
        values.put("castRange", castRange);
        values.put("effectRange", castRange);
        values.put("affectRange", AFFECT_RANGE);
        values.put("affectLimit", limit + "-0");
        return new Skill(new StatSet(values));
    }

    @Override
    public void close() {
        objects.values().forEach(object -> {
            if (object instanceof Creature creature) {
                creature.getStatus().stopHpMpRegeneration();
            }
            object.decayMe();
        });
    }
}
