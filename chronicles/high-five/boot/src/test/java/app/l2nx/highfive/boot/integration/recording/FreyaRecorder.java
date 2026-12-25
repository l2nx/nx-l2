/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.boot.integration.recording.RecordedFight.Characters;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scripts;
import java.time.Duration;
import java.util.List;
import java.util.TreeMap;
import org.springframework.context.ApplicationContext;

/** Plays the raid on Freya, by the old script or by the new one, and writes down what the client gets and what stands in the hall. */
public final class FreyaRecorder {
    private static final String NAME = "IceQueensCastleBattle";
    private static final String QUEST = "Q10286_ReunionWithSirra";
    private static final int DOOR = 23_140_101;
    private static final int SIRRA = 32_762;
    private static final int KEGOR = 18_851;
    private static final int THRONE = 29_177;
    private static final Location TOWN = new Location(83_400, 147_943, -3_404);

    private final ApplicationContext context;
    private final boolean hard;
    private final int freya;
    private final int knight;
    private final int glakias;
    private RecordedFight fight;
    private InstanceWorld run;

    private FreyaRecorder(ApplicationContext context, boolean hard) {
        this.context = context;
        this.hard = hard;
        freya = hard ? 29_180 : 29_179;
        knight = hard ? 18_856 : 18_855;
        glakias = hard ? 25_700 : 25_699;
    }

    public static List<String> record(
            ApplicationContext context, Characters characters, boolean hard, String scene, long seed) {
        final FreyaRecorder recorder = new FreyaRecorder(context, hard);
        return RecordedFight.stageAlive(context, characters, seed, fight -> recorder.play(fight, scene));
    }

    private void play(RecordedFight staged, String scene) {
        fight = staged;
        fight.act(this::enter);
        try {
            fight.record();
            look(1, 1);
            switch (scene) {
                case "won" -> won();
                case "lost" -> {
                    toGlakias();
                    look(480, 10);
                }
                case "idle" -> idle();
                case "throne" -> {
                    toTheThrone();
                    strikeAt(THRONE, 90, 70);
                    strikeAt(THRONE, 50, 70);
                    strikeAt(THRONE, 10, 70);
                }
                case "glakias" -> {
                    toGlakias();
                    strikeAt(glakias, 80, 60);
                    strikeAt(glakias, 40, 90);
                    strikeAt(glakias, 1, 20);
                }
                case "stand" -> {
                    toHerself();
                    for (int percent : new int[] {95, 75, 55, 35, 25}) {
                        strikeAt(freya, percent, 90);
                    }
                }
                case "back" -> back();
                case "unspoken" -> {
                    toTheEnd();
                    look(700, 20);
                }
                case "left" -> {
                    toTheThrone();
                    fight.act(() -> List.of(hero(), mate()).forEach(player -> {
                        player.teleToLocation(TOWN, 0, 0);
                        player.onTeleported();
                    }));
                    look(700, 20);
                }
                default -> throw new IllegalArgumentException(scene);
            }
        } finally {
            fight.act(() -> {
                InstanceManager.getInstance().destroyInstance(run.getInstanceId());
                for (Player player : List.of(hero(), mate())) {
                    InstanceManager.getInstance().deleteInstanceTime(player, hard ? 144 : 139);
                }
            });
        }
    }

    private void won() {
        click("openDoor", SIRRA, hero());
        look(100, 2);
        stand(114_730, -114_805);
        look(30, 2);
        strikeDown(THRONE, 1);
        look(110, 2);
        strikeDown(knight, 1);
        look(30, 1);
        strikeDown(glakias, 1);
        look(110, 2);
        strikeDown(freya, 0.81);
        look(60, 2);
        strikeDown(freya, 1);
        look(30, 1);
        talk(KEGOR, mate());
        click("18851-01.html", KEGOR, mate());
        click("killFreya", KEGOR, mate());
        look(400, 5);
    }

    private void idle() {
        toTheThrone();
        look(240, 5);
        for (int time = 0; time < 6; time++) {
            strikeDown(knight, 1);
            strikeDown(18_853, 1);
            look(70, 5);
        }
    }

    private void toTheThrone() {
        click("openDoor", SIRRA, hero());
        look(100, 4);
        stand(114_730, -114_805);
        look(16, 1);
    }

    private void toGlakias() {
        toTheThrone();
        strikeDown(THRONE, 1);
        look(100, 10);
        strikeDown(knight, 1);
        look(16, 2);
    }

    private void toHerself() {
        toGlakias();
        strikeDown(glakias, 1);
        look(96, 4);
    }

    private void toTheEnd() {
        toHerself();
        strikeDown(freya, 0.81);
        look(40, 4);
        strikeDown(freya, 1);
        look(24, 2);
    }

    /** Where the mate comes back to, at each stage. */
    private void back() {
        comeBack("before the door");
        click("openDoor", SIRRA, hero());
        look(20, 10);
        comeBack("door open");
        look(96, 8);
        comeBack("throne");
        strikeDown(THRONE, 1);
        comeBack("film");
        look(100, 10);
        comeBack("knights");
        strikeDown(knight, 1);
        look(16, 4);
        comeBack("glakias");
        click("portInside", SIRRA, mate());
        fight.act(() -> mate().onTeleported());
        fight.act(() -> fight.note("state mate through Sirra at " + place(mate())));
        strikeDown(glakias, 1);
        look(96, 8);
        comeBack("herself");
        strikeDown(freya, 0.81);
        look(40, 4);
        strikeDown(freya, 1);
        look(24, 4);
        comeBack("after her death");
    }

    private void comeBack(String when) {
        fight.act(() -> {
            mate().teleToLocation(TOWN, 0, 0);
            mate().onTeleported();
        });
        fight.play(Duration.ofSeconds(2));
        enterAgain(mate());
        fight.act(() -> fight.note("state mate back " + when + " at " + place(mate()) + " in "
                + (mate().getInstanceId() == run.getInstanceId())));
    }

    private static String place(Player player) {
        return player.getX() + "," + player.getY();
    }

    private void enter() {
        final Player hero = fight.player("hero", PlayerClass.WARRIOR, 85, 0);
        final Player mate = fight.player("mate", PlayerClass.WARRIOR, 85, 100);
        for (Player player : List.of(hero, mate)) {
            Lives.begin(player);
            player.setInvul(true);
        }
        final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
        hero.setParty(party);
        mate.joinParty(party);
        for (Player player : List.of(hero, mate)) {
            final QuestState quest =
                    ScriptManager.getInstance().getScript(QUEST).newQuestState(player);
            quest.setState(State.STARTED);
            quest.setCond(5);
        }
        hero.setAccessLevel(100);
        follow(entry(), jinia(), hero);
        hero.setAccessLevel(0);
        hero.onTeleported();
        mate.onTeleported();
        run = InstanceManager.getInstance().getWorld(hero);
    }

    private void enterAgain(Player player) {
        fight.act(() -> {
            follow(entry(), jinia(), player);
            player.onTeleported();
        });
    }

    private String entry() {
        return hard ? "enterHardcore" : "enterEasy";
    }

    private static Npc jinia() {
        return new Npc(NpcData.getInstance().getTemplate(32_781));
    }

    private void click(String event, int npc, Player player) {
        fight.act(() -> follow(event, run.getNpc(npc), player));
        note("clicked " + event);
    }

    /** As the link of a page does. */
    private void follow(String event, Npc npc, Player player) {
        final Quest old = ScriptManager.getInstance().getScript(NAME);
        if (old != null) {
            old.notifyEvent(event, npc, player);
        } else {
            context.getBean(Scripts.class).click(NAME, event, player, npc);
        }
    }

    private void talk(int npc, Player player) {
        fight.act(() -> run.getNpc(npc).onAction(player));
    }

    private void strikeDown(int id, double part) {
        fight.act(() -> run.getAliveNpcs(id).stream()
                .filter(Npc::isSpawned)
                .forEach(npc -> npc.reduceCurrentHp((npc.getMaxHp() * part) + 1, hero(), null)));
        note("struck " + id + " by " + part);
        look(8, 1);
    }

    private void stand(int x, int y) {
        fight.act(() -> List.of(hero(), mate()).forEach(player -> {
            player.teleToLocation(new Location(x, y, -11_200), run.getInstanceId(), 0);
            player.onTeleported();
        }));
    }

    /** A blow each second, always at the same health, from beside the boss. */
    private void strikeAt(int id, int percent, int seconds) {
        fight.act(() -> run.getAliveNpcs(id).stream()
                .filter(Npc::isSpawned)
                .findFirst()
                .ifPresent(boss -> {
                    hero().teleToLocation(
                                    new Location(boss.getX() + 200, boss.getY() + 200, boss.getZ()),
                                    run.getInstanceId(),
                                    0);
                    hero().onTeleported();
                }));
        for (int second = 0; second < seconds; second++) {
            fight.act(() -> run.getAliveNpcs(id).stream().filter(Npc::isSpawned).forEach(npc -> {
                Health.setHp(npc, npc.getMaxHp() * percent / 100.0);
                npc.reduceCurrentHp(1, hero(), null);
            }));
            look(1, 1);
        }
    }

    private void look(int seconds, int step) {
        for (int played = 0; played < seconds; played += step) {
            fight.play(Duration.ofSeconds(step));
            fight.act(() -> fight.note(state()));
        }
    }

    private void note(String what) {
        fight.act(() -> fight.note("state " + what));
    }

    private String state() {
        if (InstanceManager.getInstance().getInstance(run.getInstanceId()) == null) {
            return "state closed hero " + place(hero()) + " mate " + place(mate());
        }
        final TreeMap<Integer, Integer> standing = new TreeMap<>();
        final StringBuilder boss = new StringBuilder();
        for (Npc npc : run.getNpcs()) {
            if (!npc.isSpawned()) {
                continue;
            }
            standing.merge(npc.isDead() ? -npc.getId() : npc.getId(), 1, Integer::sum);
            if ((npc.getId() >= 29_177) && (npc.getId() <= 29_180)
                    || (npc.getId() == glakias)
                    || (npc.getId() == KEGOR)) {
                boss.append(' ')
                        .append(npc.getId())
                        .append('@')
                        .append(npc.getX() / 50)
                        .append(',')
                        .append(npc.getY() / 50)
                        .append(' ')
                        .append((int) (npc.getCurrentHp() * 100 / npc.getMaxHp()))
                        .append('%')
                        .append(npc.isInvul() ? " safe" : "")
                        .append(npc.isCoreAIDisabled() ? " paused" : "")
                        .append(npc.isRunning() ? " runs" : "");
            }
        }
        return "state " + (run.getDoor(DOOR).isOpen() ? "open" : "shut") + " " + standing + boss + " hero "
                + cond(hero())
                + (hero().isInvul() ? " safe" : "") + " mate " + cond(mate()) + " locked "
                + (InstanceManager.getInstance().getInstanceTime(hero(), hard ? 144 : 139) > 0);
    }

    private static int cond(Player player) {
        return player.getQuestState(QUEST).getCond();
    }

    private Player hero() {
        return fight.creature("hero");
    }

    private Player mate() {
        return fight.creature("mate");
    }
}
