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

import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * A readout's lines held steady: worked out again at once when what it is about changes - another hex, another unit -
 * and otherwise at most once a period, since values that change faster than about once a second cannot be read.
 */
final class SteadyLines {

    private final long periodMillis;
    private final LongSupplier clock;
    private Object subject;
    private long since;
    private boolean any;
    private List<String> lines = List.of();

    /**
     * @param periodMillis the least time between two changes for one subject
     * @param clock        the time in milliseconds
     */
    SteadyLines(long periodMillis, LongSupplier clock) {
        this.periodMillis = periodMillis;
        this.clock = clock;
    }

    /**
     * @param subject what the readout is about now
     * @param fresh   its lines as they are now
     *
     * @return the lines to show: fresh for a new subject or once the period is over, the last ones otherwise
     */
    List<String> lines(Object subject, Supplier<List<String>> fresh) {
        long now = clock.getAsLong();
        if (!any || !Objects.equals(subject, this.subject) || ((now - since) >= periodMillis)) {
            lines = List.copyOf(fresh.get());
            this.subject = subject;
            since = now;
            any = true;
        }
        return lines;
    }
}
