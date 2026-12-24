/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.EventMonster;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.world.casting.PressedSkills;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Why a player may not use a skill now, and what it is told. Each use is tried alone and in each circumstance, some also in
 * each two of those that change the answer: of two reasons the player hears the one that is asked first.
 */
public final class CastRefusals {
    private static final int WIND_STRIKE = 1_177;
    private static final int SLEEP = 1_069;
    private static final int HEAL = 1_011;
    private static final int MIGHT = 1_068;
    private static final int VOLCANO = 1_419;
    private static final int RUSH = 484;
    private static final int SILENT_MOVE = 221;
    private static final int PUMPING = 1_313;
    private static final int REELING = 1_314;
    private static final int MASS_RESURRECTION = 1_254;
    private static final int BATTLE_FORCE = 426;
    private static final int SPELL_FORCE = 427;
    private static final int SUBLIME_SELF_SACRIFICE = 1_505;
    private static final int BOX_KEY = 2_065;
    private static final int SERVITOR_HILL = 713;
    private static final int WHIRLWIND = 36;

    private static final int ANCIENT_SWORD = 9_210;
    private static final int LURE = 6_519;
    private static final int ADENA = 57;
    private static final int MONSTER = 20_148;
    private static final int MERCHANT = 30_001;
    private static final int WALL_OF_GLUDIO = 19_210_003;

    private static final int NEAR = 300;
    private static final int FAR = 2_000;
    private static final int DUEL = 1_000_000;

    private static final Pattern MESSAGE = Pattern.compile("62([0-9a-f]{8}).*");
    private static final String ACTION_FAILED = "1f";

    /** @param target the name of what is selected, {@code null} for nothing */
    private record Use(int skill, String target, boolean forced, boolean standing) {}

    private static final Map<String, Use> USES = new LinkedHashMap<>();
    /** Between them they meet every reason. */
    private static final Set<String> IN_PAIRS = Set.of(
            "strike at a monster without a step",
            "forced strike at a player without a step",
            "forced sleep of a player",
            "volcano without a step",
            "rush at a monster",
            "silent move");

    private static final Map<String, Consumer<RecordedFight>> CIRCUMSTANCES = new LinkedHashMap<>();

    static {
        USES.put("strike at a monster", new Use(WIND_STRIKE, "monster", false, false));
        USES.put("strike at a monster without a step", new Use(WIND_STRIKE, "monster", false, true));
        USES.put("strike at a player", new Use(WIND_STRIKE, "rival", false, false));
        USES.put("forced strike at a player", new Use(WIND_STRIKE, "rival", true, false));
        USES.put("forced strike at a player without a step", new Use(WIND_STRIKE, "rival", true, true));
        USES.put("forced strike at oneself", new Use(WIND_STRIKE, "hero", true, false));
        USES.put("forced strike at a merchant", new Use(WIND_STRIKE, "merchant", true, false));
        USES.put("forced sleep of a player", new Use(SLEEP, "rival", true, false));
        USES.put("strike at a wall", new Use(WIND_STRIKE, "wall", false, false));
        USES.put("heal of a monster", new Use(HEAL, "monster", false, false));
        USES.put("forced heal of a monster", new Use(HEAL, "monster", true, false));
        USES.put("might for a player", new Use(MIGHT, "rival", false, false));
        USES.put("volcano", new Use(VOLCANO, null, false, false));
        USES.put("volcano without a step", new Use(VOLCANO, null, false, true));
        USES.put("rush at a monster", new Use(RUSH, "monster", false, false));
        USES.put("whirlwind", new Use(WHIRLWIND, null, false, false));
        USES.put("silent move", new Use(SILENT_MOVE, null, false, false));
        USES.put("pumping", new Use(PUMPING, null, false, false));
        USES.put("reeling", new Use(REELING, null, false, false));
        USES.put("mass resurrection", new Use(MASS_RESURRECTION, null, false, false));
        USES.put("battle force", new Use(BATTLE_FORCE, null, false, false));
        USES.put("spell force", new Use(SPELL_FORCE, null, false, false));
        USES.put("self-sacrifice", new Use(SUBLIME_SELF_SACRIFICE, null, false, false));
        USES.put("self-sacrifice beside a monster", new Use(SUBLIME_SELF_SACRIFICE, "monster", false, false));
        USES.put("box key at a monster", new Use(BOX_KEY, "monster", false, false));
        USES.put("healing of a servitor", new Use(SERVITOR_HILL, null, false, false));

        CIRCUMSTANCES.put("paralyzed", of(hero -> hero.setParalyzed(true)));
        CIRCUMSTANCES.put("dead", of(hero -> hero.vitals().setDead(true)));
        CIRCUMSTANCES.put(
                "fishing",
                fight -> fight.act(() -> Angling.cast(
                        hero(fight),
                        fight.give(hero(fight), LURE, 1),
                        hero(fight).getLocation(),
                        false)));
        CIRCUMSTANCES.put("observing", of(hero -> ReflectionTestUtils.setField(hero, "observerMode", true)));
        CIRCUMSTANCES.put("sitting", of(hero -> Seats.take(hero)));
        CIRCUMSTANCES.put("moving silently", of(hero -> skill(SILENT_MOVE).applyEffects(hero, hero)));
        CIRCUMSTANCES.put("feigning death", of(hero -> hero.vitals().setPlayingDead(true)));
        CIRCUMSTANCES.put("without a point", of(hero -> PressedSkills.aimAt(hero, null)));
        CIRCUMSTANCES.put("nothing selected", of(hero -> hero.setTarget(null)));
        CIRCUMSTANCES.put("an item selected", CastRefusals::selectAnItem);
        CIRCUMSTANCES.put("in a duel with another", of(hero -> Duels.begin(hero, DUEL)));
        CIRCUMSTANCES.put("five seconds to go", cooling(5_500));
        CIRCUMSTANCES.put("two minutes to go", cooling(125_500));
        CIRCUMSTANCES.put("two hours to go", cooling(7_385_500));
        CIRCUMSTANCES.put(
                "held back",
                fight -> fight.act(() -> skills().forEach(id -> Cooldowns.holdBack(hero(fight), skill(id)))));
        CIRCUMSTANCES.put(
                "without a weapon", of(hero -> hero.getInventory().unEquipItemInSlot(Inventory.PAPERDOLL_RHAND)));
        CIRCUMSTANCES.put("in a peace zone", of(hero -> hero.setInsideZone(ZoneId.PEACE, true)));
        CIRCUMSTANCES.put("before a match of the olympiad", of(hero -> OlympiadMatches.enterArena(hero, 1, 1, 0)));
        CIRCUMSTANCES.put("beside a siege ally", CastRefusals::fightForOneTerritory);
        CIRCUMSTANCES.put("beside a mate of the party", CastRefusals::shareAParty);
        CIRCUMSTANCES.put(
                "a flag on the rival",
                fight -> fight.act(() -> {
                    if (fight.creature("rival") instanceof Player rival) {
                        PvpFlag.set(rival, 1);
                    }
                }));
        CIRCUMSTANCES.put("a monster of an event", CastRefusals::selectAMonsterOfAnEvent);
        CIRCUMSTANCES.put("far away", CastRefusals::moveAway);
        CIRCUMSTANCES.put("out of sight", fight -> onAGround(fight, false));
        CIRCUMSTANCES.put("beyond a gap", fight -> onAGround(fight, true));
    }

    private CastRefusals() {}

    /** @param stage plays a scene */
    public static List<String> all(Consumer<Consumer<RecordedFight>> stage) {
        final List<String> lines = new ArrayList<>();
        USES.forEach((name, use) -> {
            final String alone = outcome(stage, use, List.of());
            lines.add(name + ": " + alone);
            final List<String> telling = new ArrayList<>();
            CIRCUMSTANCES.forEach((circumstance, _) -> {
                final String outcome = outcome(stage, use, List.of(circumstance));
                if (!outcome.equals(alone)) {
                    telling.add(circumstance);
                    lines.add(name + ", " + circumstance + ": " + outcome);
                }
            });
            for (int i = 0; IN_PAIRS.contains(name) && (i < telling.size()); i++) {
                for (int j = i + 1; j < telling.size(); j++) {
                    lines.add(name + ", " + telling.get(i) + ", " + telling.get(j) + ": "
                            + outcome(stage, use, List.of(telling.get(i), telling.get(j))));
                }
            }
        });
        return lines;
    }

    private static String outcome(Consumer<Consumer<RecordedFight>> stage, Use use, List<String> circumstances) {
        final String[] outcome = new String[1];
        stage.accept(fight -> {
            gather(fight, use);
            try {
                circumstances.forEach(name -> CIRCUMSTANCES.get(name).accept(fight));
                fight.record();
                final int before = fight.recorded();
                final boolean[] begins = new boolean[1];
                fight.act(() -> begins[0] = hero(fight).useMagic(skill(use.skill), use.forced, use.standing));
                outcome[0] = begins[0] ? "begins" : "refused" + told(fight.since(before));
            } finally {
                fight.act(() -> {
                    SiegeSides.territoryWarEnded();
                    // Set by hand, without those that would say it.
                    World.getPlayers().forEach(RelationUpdates::tellChanged);
                });
            }
        });
        return outcome[0];
    }

    /** The messages by their numbers, and whether the client is let go of the button. */
    private static String told(List<String> packets) {
        final StringBuilder told = new StringBuilder();
        for (String packet : packets) {
            final int at = packet.indexOf(" hero gets ");
            if (at < 0) {
                continue;
            }
            final String body = packet.substring(at + " hero gets ".length());
            final Matcher message = MESSAGE.matcher(body);
            if (message.matches()) {
                // With what it names: the seconds that are left, for one.
                told.append(' ')
                        .append(Integer.reverseBytes(Integer.parseUnsignedInt(message.group(1), 16)))
                        .append('(')
                        .append(body.substring(10))
                        .append(')');
            } else if (body.startsWith(ACTION_FAILED)) {
                told.append(" released");
            }
        }
        return told.isEmpty() ? " in silence" : told.toString();
    }

    private static void gather(RecordedFight fight, Use use) {
        fight.act(() -> {
            final Player hero = fight.player("hero", PlayerClass.WARRIOR, 1);
            PressedSkills.aimAt(hero, hero.getLocation().clone());
            if (use.skill == RUSH) {
                fight.equip(hero, ANCIENT_SWORD);
            }
            if (use.target == null) {
                return;
            }
            switch (use.target) {
                case "monster" -> fight.monster("monster", NEAR).disableCoreAI(true);
                case "rival" -> fight.player("rival", PlayerClass.WARRIOR, NEAR);
                case "merchant" ->
                    fight.place("merchant", new Folk(NpcData.getInstance().getTemplate(MERCHANT)), NEAR);
                case "wall" -> FightScenes.door(fight, "wall", WALL_OF_GLUDIO);
                default -> {}
            }
            hero.setTarget(fight.creature(use.target));
        });
    }

    private static Consumer<RecordedFight> of(Consumer<Player> change) {
        return fight -> fight.act(() -> change.accept(hero(fight)));
    }

    private static Consumer<RecordedFight> cooling(long millis) {
        return fight -> fight.act(() -> skills().forEach(id -> Cooldowns.start(hero(fight), skill(id), millis)));
    }

    private static List<Integer> skills() {
        return USES.values().stream().map(Use::skill).distinct().toList();
    }

    private static void selectAnItem(RecordedFight fight) {
        fight.act(() -> hero(fight).setTarget(GroundItem.lay(fight.give(hero(fight), ADENA, 1), hero(fight), 1, 1, 0)));
    }

    private static void selectAMonsterOfAnEvent(RecordedFight fight) {
        fight.act(() -> {
            if (fight.creature("monster") == null) {
                return;
            }
            final EventMonster monster = new EventMonster(NpcData.getInstance().getTemplate(MONSTER));
            monster.eventSetBlockOffensiveSkills(true);
            fight.place("monster of an event", monster, NEAR).disableCoreAI(true);
            hero(fight).setTarget(monster);
        });
    }

    private static void fightForOneTerritory(RecordedFight fight) {
        final TerritoryWarManager war = mock(TerritoryWarManager.class);
        when(war.getRegisteredTerritoryId(any(Player.class))).thenReturn(81);
        fight.act(() -> {
            SiegeSides.territoryWarBegun(war);
            hero(fight).setInsideZone(ZoneId.SIEGE, true);
        });
    }

    private static void shareAParty(RecordedFight fight) {
        fight.act(() -> {
            if (fight.creature("rival") instanceof Player rival) {
                final Party party = new Party(hero(fight), PartyDistributionType.FINDERS_KEEPERS);
                hero(fight).setParty(party);
                rival.joinParty(party);
            }
        });
    }

    /** No way leads anywhere on it. */
    private static void onAGround(RecordedFight fight, boolean sight) {
        fight.playOn(new Ground(1, 1, 0, List.of()));
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.canSee(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(sight);
        fight.act(() -> Geo.bind(geo, Geo.geodata()));
    }

    private static void moveAway(RecordedFight fight) {
        fight.act(() -> {
            final Location point = PressedSkills.point(hero(fight));
            if (point != null) {
                point.setXYZ(FAR, 1, 0);
            }
            for (String name : List.of("monster", "rival")) {
                if (fight.creature(name) instanceof Creature creature) {
                    creature.setXYZ(FAR, 1, 0);
                }
            }
        });
    }

    private static Player hero(RecordedFight fight) {
        return fight.creature("hero");
    }

    private static Skill skill(int id) {
        return SkillData.getInstance().getSkill(id, 1);
    }
}
