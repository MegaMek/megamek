/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Vector;

import megamek.client.ui.clientGUI.commander.TrackStore.How;
import megamek.client.ui.clientGUI.commander.TrackStore.State;
import megamek.client.ui.clientGUI.commander.TrackStore.Track;
import megamek.common.Player;
import megamek.common.board.Coords;
import megamek.common.enums.GamePhase;
import megamek.common.equipment.EquipmentType;
import megamek.common.interfaces.IEntityRemovalConditions;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What the side knows of the enemy under double blind (tracks seen, sensor-only, last known and dropped, with their
 * contact reports), the symbols' frames, and the labels' places.
 */
class TrackAndSymbolTest {

    private CommanderTestGame test;
    private Entity hunchback;
    private Entity archer;
    private final Set<Coords> watched = new HashSet<>();
    private Optional<Entity> spotter = Optional.empty();
    private TrackStore tracks;
    private int changes;

    @BeforeAll
    static void initializeEquipment() {
        EquipmentType.initializeTypes();
    }

    @BeforeEach
    void setUp() {
        test = new CommanderTestGame();
        test.game.getOptions().getOption(OptionsConstants.ADVANCED_DOUBLE_BLIND).setValue(true);
        hunchback = test.mek(1, test.blue, "0805");
        archer = test.mek(2, test.red, "0812");
        test.game.setCurrentRound(2);
        test.game.setPhase(GamePhase.MOVEMENT);
        tracks = new TrackStore(() -> test.game, () -> test.commander, test.side, enemy -> spotter,
              watched::contains, () -> TrackStore.DEFAULT_DROP_ROUNDS);
        tracks.addListener(() -> changes++);
    }

    private void seenBy(Entity enemy, Player... players) {
        enemy.setWhoCanSee(new Vector<>(List.of(players)));
    }

    @Test
    void anEnemyTheSideHasNeverDetectedHasNoTrackAndNoReport() {
        tracks.refresh();
        assertTrue(tracks.tracks().isEmpty());
        assertTrue(tracks.allTracks().isEmpty());
        assertTrue(tracks.reports().isEmpty());
        assertEquals(0, changes);
    }

    @Test
    void aSeenEnemyIsTrackedWithWhoSawItWhereWhenAndHow() {
        seenBy(archer, test.commander);
        spotter = Optional.of(hunchback);
        tracks.refresh();
        Track track = tracks.track(2).orElseThrow();
        assertEquals(State.SEEN, track.state());
        assertEquals(Coords.parseHexNumber("0812"), track.hex());
        assertEquals(2, track.round());
        assertEquals(1, track.spotter());
        // the Hunchback is Blue's, the side the window commands: seen by its own eye
        assertEquals(How.EYE, track.how());
        assertEquals("M", track.glyph());
        assertTrue(track.report().contains("seen by " + hunchback.getShortName()), track.report());
        assertTrue(track.report().contains("0812") && track.report().contains("round 2"), track.report());
        assertEquals(List.of(track.report()), tracks.reports());
        // nothing new: no second report, no change
        int before = changes;
        tracks.refresh();
        assertEquals(1, tracks.reports().size());
        assertEquals(before, changes);
    }

    @Test
    void anEnemySeenOnlyByAnAllysUnitIsAReport() {
        Entity ally = test.mek(3, test.green, "0809");
        seenBy(archer, test.green);
        spotter = Optional.of(ally);
        tracks.refresh();
        assertEquals(How.REPORT, tracks.track(2).orElseThrow().how());
    }

    @Test
    void aSensorReturnIsTrackedWithoutItsKindOrName() {
        test.game.getOptions().getOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS).setValue(true);
        archer.addBeenDetectedBy(test.commander);
        tracks.refresh();
        Track track = tracks.track(2).orElseThrow();
        assertEquals(State.SENSOR, track.state());
        assertEquals("Contact 1", track.name());
        assertEquals("?", track.glyph());
        assertEquals(How.SENSOR, track.how());
        assertFalse(track.report().contains(archer.getShortName()), "the name is not known: " + track.report());
    }

    @Test
    void theEnemyRosterNamesASeenEnemyButNeverASensorReturn() {
        test.game.getOptions().getOption(OptionsConstants.ADVANCED_TAC_OPS_SENSORS).setValue(true);
        assertFalse(CommanderUnitList.isListedEnemy(test.commander, test.game, archer), "never detected: not listed");
        archer.addBeenDetectedBy(test.commander);
        assertFalse(CommanderUnitList.isListedEnemy(test.commander, test.game, archer),
              "known by sensors alone: its name, kind and condition are not known, so it is not listed");
        seenBy(archer, test.commander);
        assertTrue(CommanderUnitList.isListedEnemy(test.commander, test.game, archer), "seen: listed");
    }

    @Test
    void aLostEnemyStaysWhereLastSeenUntilTooOldThenIsDropped() {
        seenBy(archer, test.commander);
        tracks.refresh();
        seenBy(archer);
        // it moves on out of sight: the track keeps where it was seen, not where it is
        archer.setPosition(Coords.parseHexNumber("1014"));
        test.game.setCurrentRound(3);
        tracks.refresh();
        Track lost = tracks.track(2).orElseThrow();
        assertEquals(State.LAST_KNOWN, lost.state());
        assertEquals(Coords.parseHexNumber("0812"), lost.hex());
        assertEquals(1, lost.age(3));
        assertEquals("-1R", lost.ageBadge(3));
        assertTrue(tracks.reports().get(tracks.reports().size() - 1).startsWith("Lost contact"));
        test.game.setCurrentRound(2 + TrackStore.DEFAULT_DROP_ROUNDS);
        tracks.refresh();
        assertEquals(State.LAST_KNOWN, tracks.track(2).orElseThrow().state(), "not yet too old");
        test.game.setCurrentRound(3 + TrackStore.DEFAULT_DROP_ROUNDS);
        tracks.refresh();
        assertEquals(State.DROPPED, tracks.track(2).orElseThrow().state());
        assertTrue(tracks.tracks().isEmpty(), "a dropped track leaves the map");
        assertEquals(1, tracks.allTracks().size(), "but stays in the record");
    }

    @Test
    void aLostTrackIsDroppedWhenTheSideLooksAtItsHexAndFindsItEmpty() {
        seenBy(archer, test.commander);
        tracks.refresh();
        seenBy(archer);
        archer.setPosition(Coords.parseHexNumber("1014"));
        tracks.refresh();
        assertEquals(State.LAST_KNOWN, tracks.track(2).orElseThrow().state());
        watched.add(Coords.parseHexNumber("0812"));
        tracks.refresh();
        assertEquals(State.LAST_KNOWN, tracks.track(2).orElseThrow().state(), "not in the phase it was lost");
        test.game.setPhase(GamePhase.FIRING);
        tracks.refresh();
        assertEquals(State.DROPPED, tracks.track(2).orElseThrow().state());
        assertTrue(tracks.reports().get(tracks.reports().size() - 1).contains("no longer at 0812"));
    }

    @Test
    void aLostTrackFoundAgainIsCurrentAgainAndTheDestroyedAreDropped() {
        seenBy(archer, test.commander);
        tracks.refresh();
        seenBy(archer);
        tracks.refresh();
        seenBy(archer, test.commander);
        archer.setPosition(Coords.parseHexNumber("0912"));
        tracks.refresh();
        assertEquals(State.SEEN, tracks.track(2).orElseThrow().state());
        assertEquals(Coords.parseHexNumber("0912"), tracks.track(2).orElseThrow().hex());
        assertEquals(1, tracks.track(2).orElseThrow().contact(), "the same contact");
        archer.setDestroyed(true);
        test.game.removeEntity(2, IEntityRemovalConditions.REMOVE_DEVASTATED);
        tracks.refresh();
        assertEquals(State.DROPPED, tracks.track(2).orElseThrow().state());
        assertTrue(tracks.reports().get(tracks.reports().size() - 1).contains("destroyed"));
    }

    @Test
    void thePlayerCanDropALostTrackByHand() {
        seenBy(archer, test.commander);
        tracks.refresh();
        seenBy(archer);
        tracks.refresh();
        tracks.dropByHand(2);
        assertEquals(State.DROPPED, tracks.track(2).orElseThrow().state());
    }

    @Test
    void framesSayWhoseAUnitIsAndAStackedUnitIsSetAside() {
        assertEquals(CommanderSymbols.Frame.OWN, CommanderSymbols.frameOf(false, false));
        assertEquals(CommanderSymbols.Frame.ENEMY, CommanderSymbols.frameOf(true, false));
        assertEquals(CommanderSymbols.Frame.UNKNOWN, CommanderSymbols.frameOf(true, true));
        assertEquals("M", CommanderSymbols.glyphOf(archer));
        Point2D.Double hex = new Point2D.Double(100, 100);
        assertEquals(hex, CommanderSymbols.stacked(hex, 0, 12));
        Point2D.Double second = CommanderSymbols.stacked(hex, 1, 12);
        Point2D.Double third = CommanderSymbols.stacked(hex, 2, 12);
        double half = 12 * CommanderSymbols.FRAME;
        // each set aside clear of the one before: the frames do not overlap
        assertTrue(CommanderSymbols.frameShape(CommanderSymbols.Frame.OWN, hex, half).getBounds2D()
              .createIntersection(CommanderSymbols.frameShape(CommanderSymbols.Frame.OWN, second, half)
                    .getBounds2D()).isEmpty() || (second.distance(hex) > half * 1.5));
        assertTrue(third.distance(hex) > second.distance(hex));
        // the three frames differ in shape
        Rectangle2D own = CommanderSymbols.frameShape(CommanderSymbols.Frame.OWN, hex, half).getBounds2D();
        Rectangle2D enemy = CommanderSymbols.frameShape(CommanderSymbols.Frame.ENEMY, hex, half).getBounds2D();
        assertTrue(own.getWidth() > own.getHeight(), "a rectangle lies wide");
        assertEquals(enemy.getWidth(), enemy.getHeight(), 1e-6, "a diamond is as tall as wide");
        assertFalse(CommanderSymbols.frameShape(CommanderSymbols.Frame.ENEMY, hex, half)
              .contains(hex.x + (half * 1.1), hex.y + (half * 1.1)), "a diamond's corners are cut");
    }

    @Test
    void labelsNeverCoverASymbolOrEachOther() {
        List<LabelPlacer.Wanted> wanted = new ArrayList<>();
        // a tight cluster of symbols, each wanting a label
        for (int index = 0; index < 9; index++) {
            Rectangle2D symbol = new Rectangle2D.Double(100 + ((index % 3) * 30), 100 + ((index / 3) * 26), 20, 20);
            wanted.add(new LabelPlacer.Wanted(index, symbol, 46, 14, (index == 4) ? 1 : 0));
        }
        Map<Integer, Rectangle2D> placed = LabelPlacer.place(wanted);
        assertNotNull(placed.get(4), "the selected unit's label is placed first, so it always finds room");
        List<Rectangle2D> boxes = new ArrayList<>(placed.values());
        for (LabelPlacer.Wanted label : wanted) {
            for (Rectangle2D box : boxes) {
                assertFalse(box.intersects(label.symbol()), "a label covers symbol " + label.id());
            }
        }
        for (int first = 0; first < boxes.size(); first++) {
            for (int second = first + 1; second < boxes.size(); second++) {
                assertFalse(boxes.get(first).intersects(boxes.get(second)), "two labels overlap");
            }
        }
        // a lone symbol gets its label at its right
        Rectangle2D lone = new Rectangle2D.Double(400, 400, 20, 20);
        Rectangle2D box = LabelPlacer.place(List.of(new LabelPlacer.Wanted(99, lone, 40, 12, 0))).get(99);
        assertTrue(box.getMinX() >= lone.getMaxX());
    }

    @Test
    void theSymbolStyleIsBattleTechsCountersUntilNatoSymbolsAreChosen() {
        OverlayOptions options = new OverlayOptions();
        int[] told = { 0 };
        options.addListener(() -> told[0]++);
        options.setSymbolStyle(OverlayOptions.SymbolStyle.TACTICAL);
        assertTrue(options.showsTacticalSymbols());
        options.setSymbolStyle(OverlayOptions.SymbolStyle.STANDARD);
        assertFalse(options.showsTacticalSymbols());
        assertEquals(2, told[0]);
    }
}
