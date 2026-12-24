/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import app.l2nx.highfive.block.Silence;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.penalty.LoadPenalty;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.List;
import java.util.function.Consumer;

/**
 * What outlives the command that started it. It ends when the player is no game master any more, whatever commands the
 * new level has, or may use none of the commands that start it.
 */
public enum GameMasterStates {
    SNOOPING(player -> ChatService.getInstance().stopSnooping(player), "admin_snoop"),
    INVULNERABILITY(GameMasterStates::endInvulnerability, "admin_invul", "admin_setinvul", "admin_hide"),
    INVISIBILITY(
            GameMasterStates::endInvisibility,
            "admin_invis",
            "admin_invisible",
            "admin_setinvis",
            "admin_invis_menu",
            "admin_hide"),
    SILENCE(player -> Silence.keep(player, false), "admin_silence", "admin_hide"),
    MOVE_BY_CLICK(
            player -> setClickMove(player, ClickMove.WALKS),
            "admin_teleto",
            "admin_instant_move",
            "admin_zone_build_toggle"),
    DIET(GameMasterStates::endDiet, "admin_diet"),
    TRADE_REFUSAL(player -> Exchanges.refuse(player, false), "admin_tradeoff"),
    SUPER_HASTE(GameMasterStates::endSuperHaste, "admin_superhaste", "admin_speed", "admin_gmspeed"),
    RUN_SPEED(player -> player.getStat().setGmSpeedMultiplier(1), "admin_gmspeed"),
    PETITION(player -> PetitionManager.getInstance().leaveConsultation(player), "admin_accept_petition");

    private static final int SUPER_HASTE_SKILL = 7029;
    private static final ComponentKey<Diet> ON_DIET = ComponentKey.of(Diet.class);
    private static final ComponentKey<Clicks> CLICKS = ComponentKey.of(Clicks.class);

    private final Consumer<Player> end;
    private final List<String> commands;

    GameMasterStates(Consumer<Player> end, String... commands) {
        this.end = end;
        this.commands = List.of(commands);
    }

    /** What a click on the ground does. */
    public enum ClickMove {
        WALKS,
        JUMPS_ONCE,
        JUMPS,
        /** The place becomes a corner of the zone that is drawn. */
        MARKS
    }

    private record Diet() {}

    private record Clicks(ClickMove move) {}

    public static ClickMove clickMoveOf(Player player) {
        final Clicks clicks = CLICKS.get(player);
        return clicks == null ? ClickMove.WALKS : clicks.move();
    }

    public static void setClickMove(Player player, ClickMove move) {
        if (move == ClickMove.WALKS) {
            CLICKS.detach(player);
        } else {
            CLICKS.attach(player, new Clicks(move));
        }
    }

    /** What they carry has no weight. */
    public static boolean isOnDiet(Player player) {
        return ON_DIET.get(player) != null;
    }

    public static void setDiet(Player player, boolean diet) {
        if (diet) {
            ON_DIET.attach(player, new Diet());
        } else {
            ON_DIET.detach(player);
        }
    }

    /** The access level of a player in the world changed, and it is or was one of a game master. */
    static void rightsChanged(Player player) {
        final AdminData rights = AdminData.getInstance();
        for (GameMasterStates state : values()) {
            if (!player.isGM()
                    || state.commands.stream()
                            .noneMatch(command -> rights.hasAccess(command, player.getAccessLevel()))) {
                state.end.accept(player);
            }
        }
        // Who is invisible by a skill stays so.
        HiddenGameMasters.refresh(player);
        Questions.withdraw(player, AdminCommandHandler.class);

        if (player.isGM()) {
            GmListTable.getInstance().addNewGm(player);
        } else {
            GmListTable.getInstance().deleteGm(player);
            removeSkills(player);
        }
    }

    // An observer is invisible and invulnerable whoever it is, and gets both back when it returns.
    private static void endInvulnerability(Player player) {
        if (!Observers.isObserver(player)) {
            player.setInvul(false);
        }
    }

    private static void endInvisibility(Player player) {
        if (!Observers.isObserver(player) && !player.getEffectList().isAffectedByAbnormalType(AbnormalType.HIDE)) {
            player.setInvisible(false);
        }
    }

    private static void endSuperHaste(Player player) {
        player.stopSkillEffects(SkillFinishType.REMOVED, SUPER_HASTE_SKILL);
    }

    private static void endDiet(Player player) {
        setDiet(player, false);
        LoadPenalty.refresh(player);
    }

    private static void removeSkills(Player player) {
        if (Skills.revoke(player, SkillSource.GAME_MASTER)) {
            SkillList.showSoon(player);
        }
    }
}
