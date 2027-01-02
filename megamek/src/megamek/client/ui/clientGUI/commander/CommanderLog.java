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

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The Commander window's order log: one short line for every order the player gives, however many units it went to,
 * and one for every order refused, saying why. The panel under the map shows the latest lines.
 */
public final class CommanderLog {

    /** How many lines are kept. */
    public static final int MAX_LINES = 200;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final List<String> lines = new ArrayList<>();
    private final List<LocalTime> times = new ArrayList<>();
    private final Supplier<LocalTime> clock;

    /** A log stamped with the time of day. */
    public CommanderLog() {
        this(LocalTime::now);
    }

    /**
     * @param clock the time of day each line is stamped with
     */
    public CommanderLog(Supplier<LocalTime> clock) {
        this.clock = clock;
    }
    private final List<Runnable> listeners = new ArrayList<>();

    /**
     * @param listener told after every new line
     */
    public synchronized void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /**
     * Adds one line.
     */
    public void add(String line) {
        List<Runnable> toTell;
        synchronized (this) {
            lines.add(line);
            times.add(clock.get());
            if (lines.size() > MAX_LINES) {
                lines.remove(0);
                times.remove(0);
            }
            toTell = List.copyOf(listeners);
        }
        for (Runnable listener : toTell) {
            listener.run();
        }
    }

    /**
     * @return every line kept, oldest first
     */
    public synchronized List<String> getLines() {
        return List.copyOf(lines);
    }

    /**
     * @return every line kept, oldest first, each after the time it was logged, as {@code [14:02:37] Move: ...}
     */
    public synchronized List<String> getStampedLines() {
        List<String> stamped = new ArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            stamped.add("[" + TIME.format(times.get(index)) + "] " + lines.get(index));
        }
        return stamped;
    }

    /**
     * @return the newest line, or an empty string
     */
    public synchronized String lastLine() {
        return lines.isEmpty() ? "" : lines.get(lines.size() - 1);
    }
}
