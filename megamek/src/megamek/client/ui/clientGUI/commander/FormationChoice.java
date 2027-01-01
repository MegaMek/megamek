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
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.common.orders.FormationOrder;
import megamek.common.orders.FormationPace;
import megamek.common.orders.FormationShape;

/**
 * The separation, in hexes between neighbouring units, and the speed a formation given from the Commander window
 * takes, and the shapes the window offers with their names.
 */
public final class FormationChoice {

    /** The closest separation offered. */
    public static final int MINIMUM_SEPARATION = 1;
    /** The widest separation offered. */
    public static final int MAXIMUM_SEPARATION = 5;
    /** The separation until the player picks another. */
    public static final int DEFAULT_SEPARATION = 2;

    /** The shapes offered, in the order the window lists them. */
    public static final List<FormationShape> SHAPES = List.of(FormationShape.DIAMOND, FormationShape.SQUARE,
          FormationShape.LINE, FormationShape.COLUMN, FormationShape.WEDGE, FormationShape.VEE,
          FormationShape.ECHELON_LEFT, FormationShape.ECHELON_RIGHT);

    /**
     * How fast a formation's units move, in the words the window uses.
     */
    public enum Speed {
        /**
         * Stay together: every unit keeps to the speed of the slowest - as fast as the slowest unit can go - so none
         * runs ahead and the formation arrives as one.
         */
        TOGETHER(FormationPace.RUN, true),
        /**
         * Each at full speed: every unit goes as fast as it can; the quick ones reach their places first and wait
         * there.
         */
        FULL_SPEED(FormationPace.RUN, false);

        private final FormationPace pace;
        private final boolean keepsTogether;

        Speed(FormationPace pace, boolean keepsTogether) {
            this.pace = pace;
            this.keepsTogether = keepsTogether;
        }

        /**
         * @return how far each unit may go in a turn: up to its running speed
         */
        public FormationPace pace() {
            return pace;
        }

        /**
         * @return {@code true} if the formation is held to its slowest unit
         */
        public boolean keepsTogether() {
            return keepsTogether;
        }

        /**
         * @param order a formation order
         *
         * @return the speed it was given
         */
        public static Speed of(FormationOrder order) {
            return order.isKeepTogether() ? TOGETHER : FULL_SPEED;
        }

        /**
         * @return its name as the window shows it
         */
        public String displayName() {
            return Messages.getString("Commander.formation.speed." + name());
        }

        /**
         * @return what it means, for the menu's tooltip
         */
        public String tooltip() {
            return Messages.getString("Commander.formation.speed." + name() + ".tooltip");
        }
    }

    /** The speed until the player picks another. */
    public static final Speed DEFAULT_SPEED = Speed.TOGETHER;

    private volatile int separation = DEFAULT_SEPARATION;
    private volatile Speed speed = DEFAULT_SPEED;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    /**
     * @return the hexes between neighbouring units
     */
    public int getSeparation() {
        return separation;
    }

    /**
     * @param separation the hexes between neighbouring units, {@link #MINIMUM_SEPARATION} to
     *                   {@link #MAXIMUM_SEPARATION}
     */
    public void setSeparation(int separation) {
        if ((separation < MINIMUM_SEPARATION) || (separation > MAXIMUM_SEPARATION)) {
            throw new IllegalArgumentException("Separation must be " + MINIMUM_SEPARATION + "-"
                  + MAXIMUM_SEPARATION + ", was " + separation);
        }
        this.separation = separation;
        listeners.forEach(Runnable::run);
    }

    /**
     * @return how fast new formations move
     */
    public Speed getSpeed() {
        return speed;
    }

    /**
     * @param speed how fast new formations move
     */
    public void setSpeed(Speed speed) {
        this.speed = java.util.Objects.requireNonNull(speed);
        listeners.forEach(Runnable::run);
    }

    /**
     * @param listener called after the shape, the separation or the speed changes
     */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /**
     * @param shape a shape, or {@code null} for none
     *
     * @return its name as the Commander window shows it
     */
    public static String displayName(@Nullable FormationShape shape) {
        return Messages.getString("Commander.formation." + ((shape == null) ? "NONE" : shape.name()));
    }
}
