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
package megamek.common.scenario.editor;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import jakarta.annotation.Nullable;
import megamek.common.scenario.Scenario;
import megamek.common.scenario.ScenarioKeyChecker;
import megamek.common.scenario.ScenarioLoader;
import megamek.logging.MMLogger;

/**
 * Checks a scenario being edited. {@link #quickCheck} is cheap and runs after every change; {@link #loadCheck} runs
 * the real scenario loader, the same one Host Scenario uses, so "no problems" means the file will load.
 */
public final class ScenarioChecker {

    private static final MMLogger LOGGER = MMLogger.create(ScenarioChecker.class);

    private ScenarioChecker() {}

    /**
     * @param document    the scenario
     * @param isKnownUnit tells whether a full name is in the unit list
     *
     * @return the problems found, most serious kinds first in file order
     */
    public static List<ScenarioProblem> quickCheck(ScenarioDocument document, Predicate<String> isKnownUnit) {
        List<ScenarioProblem> problems = new ArrayList<>();
        if (document.getName().isBlank()) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.NO_NAME));
        }
        if (document.isMapFileEditable() && (document.getMapFile() == null)) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.NO_MAP));
        }
        List<ScenarioFaction> factions = document.getFactions();
        if (factions.isEmpty()) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.NO_FACTIONS));
        }
        Set<String> factionNames = new HashSet<>();
        Set<Integer> unitIds = new HashSet<>();
        Set<HexPosition> objectiveHexes = new HashSet<>();
        for (ScenarioFaction faction : factions) {
            for (ScenarioObjective objective : faction.getObjectives()) {
                checkObjective(objective, objectiveHexes, problems);
            }
            checkFaction(faction, factionNames, problems);
            for (ScenarioUnit unit : faction.getUnits()) {
                checkUnit(unit, isKnownUnit, unitIds, problems);
            }
        }
        for (ScenarioKeyChecker.UnknownKey unknownKey : document.unknownKeys()) {
            if (unknownKey.suggestion() == null) {
                problems.add(ScenarioProblem.of(ScenarioProblem.Kind.UNKNOWN_KEY, unknownKey.location()));
            } else {
                problems.add(ScenarioProblem.of(ScenarioProblem.Kind.UNKNOWN_KEY_WITH_SUGGESTION,
                      unknownKey.location(), unknownKey.suggestion()));
            }
        }
        if (document.getCommentLineCount() > 0) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.COMMENTS_DROPPED,
                  String.valueOf(document.getCommentLineCount())));
        }
        return problems;
    }

    /**
     * Writes the scenario to a temporary file and loads it as Host Scenario would, then deletes the file. Board and
     * image paths in a scenario are relative to its folder, so the file is written there.
     *
     * @param document  the scenario
     * @param directory the folder the scenario is saved in, or {@code null} for a scenario not saved yet
     *
     * @return {@link ScenarioProblem.Kind#LOADS} when it loads, else {@link ScenarioProblem.Kind#LOAD_FAILED} with the
     *       loader's reason
     */
    public static ScenarioProblem loadCheck(ScenarioDocument document, @Nullable File directory) {
        File testFile = null;
        try {
            testFile = File.createTempFile("scenario-editor-check-", ".mms", directory);
            document.save(testFile);
            Scenario scenario = new ScenarioLoader(testFile).load();
            scenario.createGame();
            LOGGER.info("[ScenarioEditor] Load check passed for {}", document.getName());
            return ScenarioProblem.of(ScenarioProblem.Kind.LOADS);
        } catch (Exception exception) {
            String reason = deepestMessage(exception);
            LOGGER.info("[ScenarioEditor] Load check failed for {}: {}", document.getName(), reason);
            return ScenarioProblem.of(ScenarioProblem.Kind.LOAD_FAILED, reason);
        } finally {
            deleteQuietly(testFile);
        }
    }

    private static void checkFaction(ScenarioFaction faction, Set<String> factionNames,
          List<ScenarioProblem> problems) {
        String name = faction.getName();
        if (name.isBlank()) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.FACTION_NO_NAME));
        } else if (!factionNames.add(name)) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.DUPLICATE_FACTION_NAME, name));
        }
        if (faction.getUnits().isEmpty()) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.FACTION_NO_UNITS, name));
        }
    }

    private static void checkUnit(ScenarioUnit unit, Predicate<String> isKnownUnit, Set<Integer> unitIds,
          List<ScenarioProblem> problems) {
        String fullName = unit.getFullName();
        if (fullName.isBlank()) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.UNIT_NO_NAME));
        } else if (!isKnownUnit.test(fullName)) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.UNIT_NOT_FOUND, fullName));
        }
        Integer id = unit.getId();
        if ((id != null) && !unitIds.add(id)) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.DUPLICATE_UNIT_ID, String.valueOf(id)));
        }
    }

    /** The loader refuses an objective with no name or hex, and two objectives in one hex. */
    private static void checkObjective(ScenarioObjective objective, Set<HexPosition> objectiveHexes,
          List<ScenarioProblem> problems) {
        String name = objective.getName();
        if (name.isBlank()) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.OBJECTIVE_NO_NAME));
        }
        HexPosition position = objective.getPosition();
        if (position == null) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.OBJECTIVE_NO_HEX, name));
        } else if (!objectiveHexes.add(position)) {
            problems.add(ScenarioProblem.of(ScenarioProblem.Kind.OBJECTIVES_SHARE_HEX, position.hexNumber()));
        }
    }

    private static String deepestMessage(Throwable throwable) {
        Throwable cause = throwable;
        while ((cause.getCause() != null) && (cause.getCause() != cause)) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return (message == null) ? cause.getClass().getSimpleName() : message;
    }

    private static void deleteQuietly(@Nullable File file) {
        if ((file != null) && file.exists() && !file.delete()) {
            LOGGER.warn("[ScenarioEditor] Could not delete the check file {}", file);
        }
    }
}
