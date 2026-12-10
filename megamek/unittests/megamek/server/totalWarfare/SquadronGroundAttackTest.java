/*
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */
package megamek.server.totalWarfare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.Vector;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import megamek.common.GameBoardTestCase;
import megamek.common.Player;
import megamek.common.Report;
import megamek.common.ToHitData;
import megamek.common.actions.WeaponAttackAction;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.equipment.WeaponMounted;
import megamek.common.game.Game;
import megamek.common.net.packets.Packet;
import megamek.common.options.OptionsConstants;
import megamek.common.units.AeroSpaceFighter;
import megamek.common.units.BipedMek;
import megamek.common.units.Crew;
import megamek.common.units.CrewType;
import megamek.common.units.Entity;
import megamek.common.units.FighterSquadron;
import megamek.common.units.Mek;
import megamek.common.weapons.Weapon;
import megamek.common.weapons.handlers.AttackHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Tests for #3321: a fighter squadron attacking a ground target fires as individual Standard Rules fighters (SO:AAR
 * p.29). Every working weapon of every active fighter gets its own attack, on that fighter's own Gunnery.
 */
class SquadronGroundAttackTest extends GameBoardTestCase {

    private static final int REPORT_HITS_ATTACK_VALUE = 3391;
    private static final int REPORT_TO_HIT = 3150;
    /** The to-hit line reads "needs", then a tooltip link around the target number. */
    private static final Pattern NEEDS = Pattern.compile("needs .*?>(\\d+)</a>");
    private static final String LASER = "ISERMediumLaser";
    private static final String PPC = "ISPPC";
    private static final String PLASMA_RIFLE = "ISPlasmaRifle";
    private static final int PPC_DAMAGE = 10;
    private static final Coords TARGET_POSITION = new Coords(4, 4);

    static {
        initializeBoard("SQUADRON_GROUND_ATTACK_BOARD", """
              size 16 17
              hex 0501 0 "" ""
              hex 0505 0 "" ""
              end"""
        );
    }

    private TWGameManager gameManager;
    private Game game;
    private Player attackerOwner;
    private Player targetOwner;

    @BeforeAll
    static void beforeAll() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void beforeEach() {
        gameManager = Mockito.spy(new TWGameManager());
        Mockito.doNothing().when(gameManager).send(any(Packet.class));
        Mockito.doNothing().when(gameManager).entityUpdate(anyInt());
        game = gameManager.getGame();
        game.setBoard(getBoard("SQUADRON_GROUND_ATTACK_BOARD"));
        game.getOptions().getOption(OptionsConstants.ADVANCED_AERO_RULES_STRATOPS_CAPITAL_FIGHTER).setValue(true);
        game.setPhase(GamePhase.LOUNGE);
        attackerOwner = new Player(0, "Attacker");
        targetOwner = new Player(1, "Defender");
        attackerOwner.setTeam(1);
        targetOwner.setTeam(2);
        game.addPlayer(0, attackerOwner);
        game.addPlayer(1, targetOwner);
    }

    @Test
    @DisplayName("A squadron's laser group strikes as one attack per laser, not one attack for the group")
    void squadronStrikeFiresEveryWeapon() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4, 4);
        BipedMek target = addMekTarget();

        List<AttackHandler> handlers = fire(squadron, groupOf(squadron, LASER), target);

        assertEquals(6, handlers.size(), "three fighters with two lasers each");
        for (AttackHandler handler : handlers) {
            assertTrue(handler.getWeaponAttackAction().isSquadronFighterWeapon());
        }
    }

    @Test
    @DisplayName("The group's heat is added once, not once per laser")
    void heatIsAddedOnce() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4, 4);
        BipedMek target = addMekTarget();
        WeaponMounted group = groupOf(squadron, LASER);
        int groupHeat = group.getHeatByBay();

        for (AttackHandler handler : fire(squadron, group, target)) {
            handler.handle(GamePhase.FIRING, new Vector<>());
        }

        assertEquals(groupHeat, squadron.heatBuildup);
    }

    @Test
    @DisplayName("Each fighter attacks on its own Gunnery")
    void eachFighterUsesItsOwnGunnery() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 1, 2, 4, 6);
        BipedMek target = addMekTarget();

        TreeSet<Integer> targetNumbers = new TreeSet<>();
        for (AttackHandler handler : fire(squadron, groupOf(squadron, LASER), target)) {
            Vector<Report> reports = new Vector<>();
            handler.handle(GamePhase.FIRING, reports);
            targetNumbers.add(targetNumberIn(reports));
        }

        assertEquals(3, targetNumbers.size(), "three different Gunnery skills give three target numbers");
        assertEquals(4, targetNumbers.last() - targetNumbers.first(), "Gunnery 2 and Gunnery 6 are 4 apart");
    }

    @Test
    @DisplayName("A fighter whose weapon group was destroyed does not fire it")
    void destroyedGroupDoesNotFire() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4, 4);
        BipedMek target = addMekTarget();
        Entity damagedFighter = squadron.getSubEntities().getFirst();
        damagedFighter.getWeaponGroupList().getFirst().setHit(true);
        squadron.updateWeaponGroups();

        List<AttackHandler> handlers = fire(squadron, groupOf(squadron, LASER), target);

        assertEquals(4, handlers.size(), "two fighters with two lasers each are left");
    }

    @Test
    @DisplayName("A squadron of one fires each weapon of its group too")
    void squadronOfOneFiresEveryWeapon() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 3, 4);
        BipedMek target = addMekTarget();

        List<AttackHandler> handlers = fire(squadron, groupOf(squadron, LASER), target);

        assertEquals(3, handlers.size());
    }

    @Test
    @DisplayName("A hit worth more than 5 points lands in 5-point groupings")
    void bigHitLandsInFivePointGroupings() throws Exception {
        FighterSquadron squadron = createSquadron(PPC, 1, 4);
        BipedMek target = addMekTarget();
        int before = remainingArmorAndStructure(target);
        WeaponMounted group = groupOf(squadron, PPC);
        WeaponAttackAction attack = new WeaponAttackAction(squadron.getId(), target.getId(),
              squadron.getEquipmentNum(group));
        attack.setSquadronFighterWeapon(squadron.getSubEntities().getFirst().getId(), true);

        AttackHandler handler = ((Weapon) group.getType())
              .getCorrectHandler(new ToHitData(2, "test"), attack, game, gameManager);
        Vector<Report> reports = new Vector<>();
        handler.handle(GamePhase.FIRING, reports);

        assertNotNull(findReport(reports, REPORT_HITS_ATTACK_VALUE), "the hit is reported with its damage value");
        assertEquals(PPC_DAMAGE, before - remainingArmorAndStructure(target), "the full damage is still dealt");
    }

    @Test
    @DisplayName("A strafing run also fires every weapon of the group")
    void strafingFiresEveryWeapon() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4, 4);
        BipedMek target = addMekTarget();

        List<AttackHandler> handlers = strafe(squadron, groupOf(squadron, LASER), target, true);

        assertEquals(6, handlers.size(), "three fighters with two lasers each");
    }

    @Test
    @DisplayName("A strafing run adds the group's heat once, on its first shot only")
    void strafingAddsHeatOnceForTheWholeRun() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4, 4);
        BipedMek target = addMekTarget();
        WeaponMounted group = groupOf(squadron, LASER);
        int groupHeat = group.getHeatByBay();

        List<AttackHandler> wholeRun = new ArrayList<>(strafe(squadron, group, target, true));
        wholeRun.addAll(strafe(squadron, group, target, false));
        for (AttackHandler handler : wholeRun) {
            handler.handle(GamePhase.FIRING, new Vector<>());
        }

        assertEquals(12, wholeRun.size(), "six lasers at each of two strafed targets");
        assertEquals(groupHeat, squadron.heatBuildup);
    }

    @Test
    @DisplayName("A group cut down by a critical hit fires no more weapons than it has left")
    void groupCutByCriticalFiresWhatIsLeft() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4, 4);
        BipedMek target = addMekTarget();
        WeaponMounted group = groupOf(squadron, LASER);
        group.setNWeapons(3);

        List<AttackHandler> handlers = fire(squadron, group, target);

        assertEquals(3, handlers.size(), "the squadron group has three lasers left");
    }

    @Test
    @DisplayName("A jammed group cannot fire: its first shot is checked in full")
    void jammedGroupDoesNotFire() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4, 4);
        BipedMek target = addMekTarget();
        WeaponMounted group = groupOf(squadron, LASER);
        group.setJammedImmediately(true);

        assertTrue(fire(squadron, group, target).isEmpty());
    }

    @Test
    @DisplayName("A later shot of the group misses if the group's first shot left it jammed")
    void laterShotMissesIfTheGroupJammed() throws Exception {
        FighterSquadron squadron = createSquadron(LASER, 2, 4, 4);
        WeaponMounted group = groupOf(squadron, LASER);
        BipedMek workingTarget = addMekTarget();
        int before = remainingArmorAndStructure(workingTarget);
        laterShot(squadron, group, workingTarget).handle(GamePhase.FIRING, new Vector<>());
        assertTrue(remainingArmorAndStructure(workingTarget) < before, "a working group's later shot hits");

        // As an Ultra AC's jam roll on the group's first shot would leave it
        group.setJammed(true);
        BipedMek jammedTarget = addMekTarget();
        before = remainingArmorAndStructure(jammedTarget);
        laterShot(squadron, group, jammedTarget).handle(GamePhase.FIRING, new Vector<>());

        assertEquals(before, remainingArmorAndStructure(jammedTarget), "a jammed group's later shot misses");
    }

    @Test
    @DisplayName("A plasma rifle hit is not split into groupings, so its heat is rolled once")
    void plasmaRifleHeatIsRolledOnce() throws Exception {
        FighterSquadron squadron = createSquadron(PLASMA_RIFLE, 1, 4);
        WeaponMounted group = groupOf(squadron, PLASMA_RIFLE);
        for (int attempt = 0; attempt < 20; attempt++) {
            BipedMek target = addMekTarget();
            WeaponAttackAction attack = new WeaponAttackAction(squadron.getId(), target.getId(),
                  squadron.getEquipmentNum(group));
            attack.setSquadronFighterWeapon(squadron.getSubEntities().getFirst().getId(), true);
            AttackHandler handler = ((Weapon) group.getType())
                  .getCorrectHandler(new ToHitData(2, "test"), attack, game, gameManager);

            handler.handle(GamePhase.FIRING, new Vector<>());

            // One roll of 1D6 heat; two groupings would add a second roll (up to 12)
            assertTrue(target.heatFromExternal <= 6, "plasma heat " + target.heatFromExternal + " is more than 1D6");
            assertFalse(target.heatFromExternal == 0, "the plasma heat is applied");
        }
    }

    /** A later single-weapon shot of the group that is sure to hit. */
    private AttackHandler laterShot(FighterSquadron squadron, WeaponMounted group, Entity target) {
        WeaponAttackAction attack = new WeaponAttackAction(squadron.getId(), target.getId(),
              squadron.getEquipmentNum(group));
        attack.setSquadronFighterWeapon(squadron.getSubEntities().get(1).getId(), false);
        return ((Weapon) group.getType()).getCorrectHandler(new ToHitData(2, "test"), attack, game, gameManager);
    }

    /** One target of a strafing run, with the handlers marked the way the game manager marks them. */
    private List<AttackHandler> strafe(Entity attacker, WeaponMounted group, Entity target, boolean isFirstShot) {
        WeaponAttackAction attack = new WeaponAttackAction(attacker.getId(), target.getId(),
              attacker.getEquipmentNum(group));
        attack.setStrafing(true);
        attack.setStrafingFirstShot(isFirstShot);
        List<AttackHandler> handlers = SquadronGroundAttack.fire((Weapon) group.getType(), attack, game, gameManager);
        for (AttackHandler handler : handlers) {
            handler.setStrafing(attack.isStrafing());
            handler.setStrafingFirstShot(attack.isStrafingFirstShot());
        }
        return handlers;
    }

    private List<AttackHandler> fire(Entity attacker, WeaponMounted group, Entity target) {
        WeaponAttackAction attack = new WeaponAttackAction(attacker.getId(), target.getId(),
              attacker.getEquipmentNum(group));
        return SquadronGroundAttack.fire((Weapon) group.getType(), attack, game, gameManager);
    }

    private static WeaponMounted groupOf(Entity attacker, String weaponName) {
        for (WeaponMounted group : attacker.getWeaponGroupList()) {
            if (group.getType().getInternalName().equals(EquipmentType.get(weaponName).getInternalName())) {
                return group;
            }
        }
        throw new AssertionError("no " + weaponName + " group on " + attacker.getShortName());
    }

    /** A squadron in the air above the board, one fighter per Gunnery skill given. */
    private FighterSquadron createSquadron(String weaponName, int weaponsPerFighter, int... gunnerySkills)
          throws Exception {
        List<AeroSpaceFighter> fighters = new ArrayList<>();
        for (int gunnery : gunnerySkills) {
            fighters.add(createFighter(weaponName, weaponsPerFighter, gunnery));
        }
        FighterSquadron squadron = new FighterSquadron("Alpha");
        squadron.setGame(game);
        squadron.setId(game.getNextEntityId());
        squadron.setCrew(new Crew(CrewType.SINGLE));
        squadron.setOwner(attackerOwner);
        game.addEntity(squadron);
        for (AeroSpaceFighter fighter : fighters) {
            squadron.load(fighter, false);
        }
        squadron.updateSkills();
        squadron.updateWeaponGroups();
        squadron.loadAllWeapons();
        placeInTheAir(squadron);
        game.setPhase(GamePhase.FIRING);
        return squadron;
    }

    private AeroSpaceFighter createFighter(String weaponName, int weaponCount, int gunnery) throws Exception {
        AeroSpaceFighter fighter = new AeroSpaceFighter();
        fighter.setGame(game);
        fighter.setId(game.getNextEntityId());
        fighter.setChassis("Test Fighter");
        fighter.setModel("Gunnery " + gunnery + " #" + fighter.getId());
        Crew crew = new Crew(CrewType.SINGLE);
        crew.setGunnery(gunnery, 0);
        fighter.setCrew(crew);
        fighter.setOwner(attackerOwner);
        fighter.setWeight(50);
        for (int i = 0; i < weaponCount; i++) {
            fighter.addEquipment(EquipmentType.get(weaponName), AeroSpaceFighter.LOC_NOSE);
        }
        game.addEntity(fighter);
        fighter.updateWeaponGroups();
        return fighter;
    }

    private void placeInTheAir(Entity attacker) {
        attacker.setPosition(new Coords(4, 0));
        attacker.setAltitude(3);
        attacker.setDeployed(true);
        // A strike may only hit a target along the flight path
        attacker.addPassedThrough(TARGET_POSITION);
    }

    private BipedMek addMekTarget() {
        BipedMek target = new BipedMek();
        target.setGame(game);
        target.setId(game.getNextEntityId());
        target.setChassis("Test Mek");
        target.setModel("Target");
        target.setCrew(new Crew(CrewType.SINGLE));
        target.setOwner(targetOwner);
        target.setWeight(50.0);
        target.autoSetInternal();
        for (int location = 0; location < target.locations(); location++) {
            target.initializeArmor(20, location);
            if (target.hasRearArmor(location)) {
                target.initializeRearArmor(20, location);
            }
        }
        game.addEntity(target);
        target.setPosition(TARGET_POSITION);
        target.setFacing(0);
        target.setDeployed(true);
        return target;
    }

    private static Report findReport(Vector<Report> reports, int messageId) {
        for (Report report : reports) {
            if (report.messageId == messageId) {
                return report;
            }
        }
        return null;
    }

    private static int targetNumberIn(Vector<Report> reports) {
        Report report = findReport(reports, REPORT_TO_HIT);
        assertNotNull(report, "the attack reports its target number");
        Matcher matcher = NEEDS.matcher(report.text());
        assertTrue(matcher.find(), "the line shows a target number: " + report.text());
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException exception) {
            return fail("the target number is not a number: " + matcher.group(1));
        }
    }

    private static int remainingArmorAndStructure(Mek mek) {
        int remaining = 0;
        for (int location = 0; location < mek.locations(); location++) {
            remaining += mek.getArmor(location) + mek.getInternal(location);
            if (mek.hasRearArmor(location)) {
                remaining += mek.getArmor(location, true);
            }
        }
        return remaining;
    }
}
