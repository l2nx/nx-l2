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
package app.l2nx.highfive.entity.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterClanMember;

@SingleWriter
public class ClanMember {
    static final int LEADER_RANK = 1;
    // Not confirmed on retail.
    private static final int DEFAULT_RANK = 5;
    private static final int ACADEMY_RANK = 9;

    private final Clan clan;

    private int objectId;
    private String name;
    private String title;
    private int powerGrade;
    private int level;
    private int classId;
    private boolean sex;
    private int raceOrdinal;

    private Player player;

    private int pledgeType;
    private int apprentice;
    private int sponsor;

    public ClanMember(Clan clan, CharacterClanMember clanMember) {
        if (clan == null) {
            throw new IllegalArgumentException("Cannot create a Clan Member with a null clan.");
        }

        this.clan = clan;
        name = clanMember.name();
        level = clanMember.level();
        classId = clanMember.classId();
        objectId = clanMember.objectId();
        pledgeType = clanMember.pledgeType();
        title = clanMember.title();
        powerGrade = clanMember.powerGrade() == 0 ? DEFAULT_RANK : clanMember.powerGrade();
        apprentice = clanMember.apprenticeId();
        sponsor = clanMember.sponsorId();
        sex = clanMember.sex() == Sex.FEMALE;
        raceOrdinal = clanMember.race().ordinal();
    }

    ClanMember(Clan clan, Player player, int pledgeType) {
        this.clan = clan;
        this.player = player;
        this.pledgeType = pledgeType;
        powerGrade = pledgeType == Clan.SUBUNIT_ACADEMY ? ACADEMY_RANK : DEFAULT_RANK;
    }

    /** The founder of the clan. */
    public ClanMember(Clan clan, Player founder) {
        this(clan, founder, 0);
        powerGrade = LEADER_RANK;
    }

    public Clan getClan() {
        WorldPartition.assertOwner();
        return clan;
    }

    public Player getPlayer() {
        WorldPartition.assertOwner();
        return player;
    }

    public void setPlayer(Player player) {
        WorldPartition.assertOwner();
        if ((player == null) && (this.player != null)) {
            // Snapshot the data, since the member outlives the player instance.
            name = this.player.getName();
            level = this.player.getLevel();
            classId = this.player.getPlayerClass().getId();
            objectId = this.player.getObjectId();
            title = this.player.getTitle();
            sex = this.player.getAppearance().isFemale();
            raceOrdinal = this.player.getRace().ordinal();
        }

        if (player != null) {
            clan.addSkillEffects(player);
            if ((clan.getLevel() > 3) && player.isClanLeader()) {
                SiegeManager.getInstance().addSiegeSkills(player);
            }

            if (player.isClanLeader()) {
                powerGrade = LEADER_RANK;
                clan.setLeader(this);
            }
        }

        this.player = player;
    }

    public boolean isOnline() {
        WorldPartition.assertOwner();
        return (player != null) && player.isOnline() && !player.isInOfflineMode();
    }

    public int getClassId() {
        WorldPartition.assertOwner();
        return player != null ? player.getPlayerClass().getId() : classId;
    }

    public int getLevel() {
        WorldPartition.assertOwner();
        return player != null ? player.getLevel() : level;
    }

    public String getName() {
        WorldPartition.assertOwner();
        return player != null ? player.getName() : name;
    }

    public int getObjectId() {
        WorldPartition.assertOwner();
        return player != null ? player.getObjectId() : objectId;
    }

    public String getTitle() {
        WorldPartition.assertOwner();
        return player != null ? player.getTitle() : title;
    }

    public int getPledgeType() {
        WorldPartition.assertOwner();
        return pledgeType;
    }

    public void setPledgeType(int pledgeType) {
        WorldPartition.assertOwner();
        this.pledgeType = pledgeType;
        ClanTable.getInstance().changeMemberPledgeType(getObjectId(), pledgeType);
    }

    public int getPowerGrade() {
        WorldPartition.assertOwner();
        return powerGrade;
    }

    public void setPowerGrade(int powerGrade) {
        WorldPartition.assertOwner();
        this.powerGrade = powerGrade;
        ClanTable.getInstance().changeMemberPowerGrade(getObjectId(), powerGrade);
    }

    public ClanPrivileges getPrivileges() {
        WorldPartition.assertOwner();
        return clan.getLeaderId() == getObjectId() ? ClanPrivileges.ALL : clan.getRankPrivs(powerGrade);
    }

    public int getRaceOrdinal() {
        WorldPartition.assertOwner();
        return player != null ? player.getRace().ordinal() : raceOrdinal;
    }

    public boolean getSex() {
        WorldPartition.assertOwner();
        return player != null ? player.getAppearance().isFemale() : sex;
    }

    public int getSponsor() {
        WorldPartition.assertOwner();
        return sponsor;
    }

    public int getApprentice() {
        WorldPartition.assertOwner();
        return apprentice;
    }

    /**
     * @return the apprentice's or sponsor's name, "Error" when the id names no member of the clan any more (the client
     *     shows it as the name), or {@code null} when the member has neither.
     */
    public String getApprenticeOrSponsorName() {
        WorldPartition.assertOwner();
        if (this.apprentice != 0) {
            final ClanMember apprentice = clan.getClanMember(this.apprentice);
            if (apprentice != null) {
                return apprentice.getName();
            }

            return "Error";
        }

        if (this.sponsor != 0) {
            final ClanMember sponsor = clan.getClanMember(this.sponsor);
            if (sponsor != null) {
                return sponsor.getName();
            }

            return "Error";
        }

        return null;
    }

    /** The two ends of a link are stored apart, so a crash may leave one of them. */
    void forgetOneSidedLinks() {
        final ClanMember itsApprentice = clan.getClanMember(apprentice);
        if ((itsApprentice == null) || (itsApprentice.sponsor != objectId)) {
            apprentice = 0;
        }
        final ClanMember itsSponsor = clan.getClanMember(sponsor);
        if ((itsSponsor == null) || (itsSponsor.apprentice != objectId)) {
            sponsor = 0;
        }
    }

    public void setApprenticeAndSponsor(int apprentice, int sponsor) {
        WorldPartition.assertOwner();
        this.apprentice = apprentice;
        this.sponsor = sponsor;
        ClanTable.getInstance().changeMemberApprenticeAndSponsor(getObjectId(), apprentice, sponsor);
    }
}
