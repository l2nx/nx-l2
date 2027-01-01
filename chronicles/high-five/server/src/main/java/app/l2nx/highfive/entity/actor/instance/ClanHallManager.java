/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.residences.ClanHall.ClanHallFunction;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.residence.RentDialog;
import app.l2nx.highfive.residence.Rental;
import app.l2nx.highfive.residence.view.ClanHallDecorationShown;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.StringTokenizer;
import lombok.RequiredArgsConstructor;

@SingleWriter
public class ClanHallManager extends Merchant {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    protected static final int COND_OWNER_FALSE = 0;
    protected static final int COND_ALL_FALSE = 1;
    protected static final int COND_BUSY_BECAUSE_OF_SIEGE = 2;
    protected static final int COND_OWNER = 3;

    private int clanHallId = -1;

    public ClanHallManager(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.ClanHallManager);
    }

    @Override
    public boolean isWarehouse() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        if (getClanHall().isSiegableHall() && ((SiegableHall) getClanHall()).isInSiege()) {
            return;
        }

        final int condition = validateCondition(player);
        if (condition <= COND_ALL_FALSE) {
            return;
        }

        if (condition == COND_OWNER) {
            final StringTokenizer st = new StringTokenizer(command, " ");
            final String actualCommand = st.nextToken();
            String val = "";
            if (st.countTokens() >= 1) {
                val = st.nextToken();
            }

            if (isRefusedFunctions(player, actualCommand)) {
                return;
            }

            if (actualCommand.equalsIgnoreCase("banish_foreigner")) {
                final HtmlDialog html = new HtmlDialog(getObjectId());
                if (player.hasAccess(ClanAccess.HALL_BANISH)) {
                    if (val.equalsIgnoreCase("list")) {
                        html.setFile(player, "data/html/clanHallManager/banish-list.htm");
                    } else if (val.equalsIgnoreCase("banish")) {
                        getClanHall().banishForeigners();
                        html.setFile(player, "data/html/clanHallManager/banish.htm");
                    }
                } else {
                    html.setFile(player, "data/html/clanHallManager/not_authorized.htm");
                }

                sendHtmlMessage(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("manage_vault")) {
                final HtmlDialog html = new HtmlDialog(getObjectId());
                if (player.hasAccess(ClanAccess.ACCESS_WAREHOUSE)) {
                    if (getClanHall().getLease() <= 0) {
                        html.setFile(player, "data/html/clanHallManager/vault-chs.htm");
                    } else {
                        html.setFile(player, "data/html/clanHallManager/vault.htm");
                        html.replace("%rent%", String.valueOf(getClanHall().getLease()));
                        html.replace(
                                "%date%",
                                Instant.ofEpochMilli(getClanHall().getPaidUntil())
                                        .atZone(ClockBridge.wallClock().getZone())
                                        .format(DATE_FORMAT));
                    }

                    sendHtmlMessage(player, html);
                } else {
                    html.setFile(player, "data/html/clanHallManager/not_authorized.htm");
                    sendHtmlMessage(player, html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("door")) {
                final HtmlDialog html = new HtmlDialog(getObjectId());
                if (player.hasAccess(ClanAccess.HALL_OPEN_DOOR)) {
                    if (val.equalsIgnoreCase("open")) {
                        getClanHall().openCloseDoors(true);
                        html.setFile(player, "data/html/clanHallManager/door-open.htm");
                    } else if (val.equalsIgnoreCase("close")) {
                        getClanHall().openCloseDoors(false);
                        html.setFile(player, "data/html/clanHallManager/door-close.htm");
                    } else {
                        html.setFile(player, "data/html/clanHallManager/door.htm");
                    }

                    sendHtmlMessage(player, html);
                } else {
                    html.setFile(player, "data/html/clanHallManager/not_authorized.htm");
                    sendHtmlMessage(player, html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("functions")) {
                if (val.equalsIgnoreCase("tele")) {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    if (getClanHall().getFunction(ClanHall.FUNC_TELEPORT) == null) {
                        html.setFile(player, "data/html/clanHallManager/chamberlain-nac.htm");
                    } else {
                        html.setFile(
                                player,
                                "data/html/clanHallManager/tele" + getClanHall().getLocation()
                                        + getClanHall()
                                                .getFunction(ClanHall.FUNC_TELEPORT)
                                                .getLevel() + ".htm");
                    }

                    sendHtmlMessage(player, html);
                } else if (val.equalsIgnoreCase("item_creation")) {
                    if (getClanHall().getFunction(ClanHall.FUNC_ITEM_CREATE) == null) {
                        final HtmlDialog html = new HtmlDialog(getObjectId());
                        html.setFile(player, "data/html/clanHallManager/chamberlain-nac.htm");
                        sendHtmlMessage(player, html);
                        return;
                    }

                    if (st.countTokens() < 1) {
                        return;
                    }

                    final int valbuy = Integer.parseInt(st.nextToken())
                            + (getClanHall()
                                            .getFunction(ClanHall.FUNC_ITEM_CREATE)
                                            .getLevel()
                                    * 100000);
                    Shops.getInstance().open(this, player, valbuy, ShopTerms.CLAN_HALL);
                } else if (val.equalsIgnoreCase("support")) {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    if (getClanHall().getFunction(ClanHall.FUNC_SUPPORT) == null) {
                        html.setFile(player, "data/html/clanHallManager/chamberlain-nac.htm");
                    } else {
                        html.setFile(
                                player,
                                "data/html/clanHallManager/support"
                                        + getClanHall()
                                                .getFunction(ClanHall.FUNC_SUPPORT)
                                                .getLevel() + ".htm");
                        html.replace("%mp%", String.valueOf((int) getCurrentMp()));
                    }

                    sendHtmlMessage(player, html);
                } else if (val.equalsIgnoreCase("back")) {
                    showChatWindow(player);
                } else {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/clanHallManager/functions.htm");
                    if (getClanHall().getFunction(ClanHall.FUNC_RESTORE_EXP) != null) {
                        html.replace(
                                "%xp_regen%",
                                String.valueOf(getClanHall()
                                        .getFunction(ClanHall.FUNC_RESTORE_EXP)
                                        .getLevel()));
                    } else {
                        html.replace("%xp_regen%", "0");
                    }

                    if (getClanHall().getFunction(ClanHall.FUNC_RESTORE_HP) != null) {
                        html.replace(
                                "%hp_regen%",
                                String.valueOf(getClanHall()
                                        .getFunction(ClanHall.FUNC_RESTORE_HP)
                                        .getLevel()));
                    } else {
                        html.replace("%hp_regen%", "0");
                    }

                    if (getClanHall().getFunction(ClanHall.FUNC_RESTORE_MP) != null) {
                        html.replace(
                                "%mp_regen%",
                                String.valueOf(getClanHall()
                                        .getFunction(ClanHall.FUNC_RESTORE_MP)
                                        .getLevel()));
                    } else {
                        html.replace("%mp_regen%", "0");
                    }

                    sendHtmlMessage(player, html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("manage")) {
                manage(player, val, st);
                return;
            } else if (actualCommand.equalsIgnoreCase("support")) {
                if (CursedHolders.isHolder(player)) {
                    player.tell(ServerText.CURSED_WEAPON_NO_BUFFS);
                    return;
                }

                // The page stays open when the rent ends.
                final ClanHallFunction support = getClanHall().getFunction(ClanHall.FUNC_SUPPORT);
                if ((support == null) || (support.getLevel() == 0)) {
                    return;
                }

                setTarget(player);
                Skill skill;
                if (val.isEmpty()) {
                    return;
                }

                try {
                    final int skillId = Integer.parseInt(val);
                    try {
                        int skillLevel = 0;
                        if (st.countTokens() >= 1) {
                            skillLevel = Integer.parseInt(st.nextToken());
                        }

                        skill = SkillData.getInstance().getSkill(skillId, skillLevel);
                        if (skill.hasEffectType(EffectType.SUMMON)) {
                            player.doSimultaneousCast(skill);
                        } else {
                            final int mpCost = skill.getMpConsume() + skill.getMpInitialConsume();

                            if ((getCurrentMp() >= mpCost)
                                    || GameSettings.CLAN_HALL.get().magicCostsNoMp()) {
                                doCast(skill);
                            } else {
                                final HtmlDialog html = new HtmlDialog(getObjectId());
                                html.setFile(player, "data/html/clanHallManager/support-no_mana.htm");
                                html.replace("%mp%", String.valueOf((int) getCurrentMp()));
                                sendHtmlMessage(player, html);
                                return;
                            }
                        }

                        final HtmlDialog html = new HtmlDialog(getObjectId());
                        html.setFile(player, "data/html/clanHallManager/support-done.htm");
                        html.replace("%mp%", String.valueOf((int) getCurrentMp()));
                        sendHtmlMessage(player, html);
                    } catch (Exception e) {
                        player.tell(ServerText.INVALID_SKILL_LEVEL);
                    }
                } catch (Exception e) {
                    player.tell(ServerText.INVALID_SKILL_LEVEL);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("list_back")) {
                final HtmlDialog html = new HtmlDialog(getObjectId());
                html.setFile(player, pageForTheOwner());
                html.replace("%objectId%", String.valueOf(getObjectId()));
                html.replace("%npcname%", getName());
                sendHtmlMessage(player, html);
                return;
            } else if (actualCommand.equalsIgnoreCase("support_back")) {
                showSupport(player);
                return;
            } else if (actualCommand.equalsIgnoreCase("goto")) {
                final ClanHallFunction function = getClanHall().getFunction(ClanHall.FUNC_TELEPORT);
                if (function != null) {
                    final int teleportLevel = function.getLevel();
                    if (teleportLevel > 0) {
                        final TeleportHolder holder =
                                TeleporterData.getInstance().getHolder(getId(), "tel" + teleportLevel);
                        if (holder != null) {
                            holder.doTeleport(player, this, Integer.parseInt(command.split(" ")[1]));
                            player.tell(ActionCancelled.INSTANCE);
                        }
                    }
                }
                return;
            }
        }

        super.onBypassFeedback(player, command);
    }

    /** A player who is refused is shown the page that says no. */
    private boolean isRefusedFunctions(Player player, String command) {
        final boolean function = command.equalsIgnoreCase("functions")
                || command.equalsIgnoreCase("support")
                || command.equalsIgnoreCase("support_back")
                || command.equalsIgnoreCase("goto");
        if (!function || player.hasAccess(ClanAccess.HALL_FUNCTIONS)) {
            return false;
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, "data/html/clanHallManager/not_authorized.htm");
        sendHtmlMessage(player, html);
        return true;
    }

    private void showSupport(Player player) {
        // The page stays open when the rent ends.
        final ClanHallFunction support = getClanHall().getFunction(ClanHall.FUNC_SUPPORT);
        if ((support == null) || (support.getLevel() == 0)) {
            return;
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, "data/html/clanHallManager/support" + support.getLevel() + ".htm");
        html.replace("%mp%", String.valueOf((int) getStatus().getCurrentMp()));
        sendHtmlMessage(player, html);
    }

    private void manage(Player player, String chosen, StringTokenizer asked) {
        if (!player.hasAccess(ClanAccess.HALL_MANAGE_FUNCTIONS)) {
            final HtmlDialog html = new HtmlDialog(1);
            html.setFile(player, "data/html/clanHallManager/not_authorized.htm");
            sendHtmlMessage(player, html);
            return;
        }
        if (chosen.equalsIgnoreCase("back")) {
            showChatWindow(player);
            return;
        }

        final ClanHall hall = getClanHall();
        final RentDialog.Menu menu = RentDialog.Menu.of(chosen);
        if ((menu == null) || ((menu == RentDialog.Menu.DECORATION) && hall.isSiegableHall())) {
            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(
                    player,
                    hall.isSiegableHall()
                            ? "data/html/clanHallManager/manage_siegable.htm"
                            : "data/html/clanHallManager/manage.htm");
            sendHtmlMessage(player, html);
            return;
        }
        RentDialog.OF_A_CLAN_HALL.open(player, this, new RentedHall(hall), menu, asked);
    }

    @RequiredArgsConstructor
    private final class RentedHall implements RentDialog.Residence {
        private final ClanHall hall;

        @Override
        public boolean hasOwner() {
            return hall.getOwnerId() != 0;
        }

        @Override
        public int grade() {
            return hall.getGrade();
        }

        @Override
        public ClanHallFunction rented(Rental rental) {
            return hall.getFunction(typeOf(rental));
        }

        @Override
        public boolean rent(Player player, Rental rental, int level, int fee, long periodMillis, boolean added) {
            if (!hall.updateFunctions(player, typeOf(rental), level, fee, periodMillis, added)) {
                return false;
            }
            revalidateDeco(player);
            return true;
        }

        private static int typeOf(Rental rental) {
            return switch (rental) {
                case HP -> ClanHall.FUNC_RESTORE_HP;
                case MP -> ClanHall.FUNC_RESTORE_MP;
                case EXP -> ClanHall.FUNC_RESTORE_EXP;
                case TELEPORT -> ClanHall.FUNC_TELEPORT;
                case SUPPORT -> ClanHall.FUNC_SUPPORT;
                case ITEMS -> ClanHall.FUNC_ITEM_CREATE;
                case CURTAINS -> ClanHall.FUNC_DECO_CURTAINS;
                case FRONT_PLATFORM -> ClanHall.FUNC_DECO_FRONTPLATEFORM;
            };
        }
    }

    private void sendHtmlMessage(Player player, HtmlDialog html) {
        html.replace("%objectId%", String.valueOf(getObjectId()));
        html.replace("%npcId%", String.valueOf(getId()));
        player.showHtml(html);
    }

    @Override
    public void showChatWindow(Player player) {
        WorldPartition.assertOwner();
        player.tell(ActionCancelled.INSTANCE);
        String fileName = "data/html/clanHallManager/chamberlain-no.htm";

        final int condition = validateCondition(player);
        if (condition == COND_OWNER) {
            fileName = pageForTheOwner();
        } else if (condition == COND_OWNER_FALSE) {
            fileName = "data/html/clanHallManager/chamberlain-of.htm";
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, fileName);
        html.replace("%objectId%", String.valueOf(getObjectId()));
        html.replace("%npcId%", String.valueOf(getId()));
        player.showHtml(html);
    }

    private String pageForTheOwner() {
        final String own = "data/html/clanHallManager/chamberlain-" + getId() + ".htm";
        return HtmCache.getInstance().contains(own) ? own : "data/html/clanHallManager/chamberlain.htm";
    }

    public boolean isOwner(Player player) {
        WorldPartition.assertOwner();
        return validateCondition(player) == COND_OWNER;
    }

    /** @return 0 when the hall has no such function, or not any more */
    public int levelOfItemCreation() {
        WorldPartition.assertOwner();
        final ClanHall hall = getClanHall();
        final ClanHall.ClanHallFunction function = hall == null ? null : hall.getFunction(ClanHall.FUNC_ITEM_CREATE);
        return function == null ? 0 : function.getLevel();
    }

    protected int validateCondition(Player player) {
        if (getClanHall() == null) {
            return COND_ALL_FALSE;
        }

        if (player.isGM()) {
            return COND_OWNER;
        }

        if (player.getClan() != null) {
            if (getClanHall().getOwnerId() == player.getClanId()) {
                return COND_OWNER;
            }

            return COND_OWNER_FALSE;
        }

        return COND_ALL_FALSE;
    }

    public ClanHall getClanHall() {
        WorldPartition.assertOwner();
        if (clanHallId < 0) {
            ClanHall temp = ClanHallTable.getInstance().getNearbyClanHall(getX(), getY(), 500);
            if (temp == null) {
                temp = CHSiegeManager.getInstance().getNearbyClanHall(this);
            }

            if (temp != null) {
                clanHallId = temp.getId();
            }

            if (clanHallId < 0) {
                return null;
            }
        }

        return ClanHallTable.getInstance().getClanHallById(clanHallId);
    }

    private void revalidateDeco(Player player) {
        final AuctionableHall ch = ClanHallTable.getInstance().getClanHallByOwner(player.getClan());
        if (ch == null) {
            return;
        }

        player.tell(ClanHallDecorationShown.of(ch));
    }
}
