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
import megamek.common.game.Game;
import megamek.common.orders.ContactRule;
import megamek.common.units.Entity;

/**
 * The commander's intent for the force, as an operations order states it: its purpose and end state, the losses at
 * which the force is to withdraw, and the contact rule - weapons free, tight or hold. Only what CASPAR honours, or what
 * the window acts on itself, is kept: the contact rule goes with every formation's orders; the loss threshold is
 * watched by the window, which raises an urgent alert offering the withdrawal when it is reached.
 */
public final class CommanderIntent {

    /**
     * What the force is for. Each sets CASPAR's five behaviour dials - caution, avoidance, aggression, mutual support
     * and bravery - so the purpose changes how it fights, not only what the log says.
     */
    public enum Purpose {
        NONE(-1, -1, -1, -1, -1),
        DESTROY(5, 3, 8, 6, 7),
        HOLD(7, 5, 4, 7, 8),
        RECON(5, 8, 2, 3, 3),
        DELAY(5, 6, 5, 5, 5),
        PRESERVE(6, 9, 3, 8, 2);

        private final int[] dials;

        Purpose(int caution, int avoid, int aggression, int mutualSupport, int bravery) {
            dials = new int[] { caution, avoid, aggression, mutualSupport, bravery };
        }

        /** @return the purpose's name in the row */
        public String displayName() {
            return megamek.client.ui.Messages.getString("Commander.intent.purpose." + name());
        }

        /** @return what it sets, for the tooltip */
        public String tooltip() {
            return megamek.client.ui.Messages.getString("Commander.intent.purpose." + name() + ".tooltip");
        }
    }

    /** How the commander wants things to stand at the end: it shifts the purpose's bravery and avoidance. */
    public enum EndState {
        NONE(0, 0), ENEMY_DESTROYED(2, -1), GROUND_HELD(1, 0), FORCE_INTACT(-2, 2);

        private final int bravery;
        private final int avoid;

        EndState(int bravery, int avoid) {
            this.bravery = bravery;
            this.avoid = avoid;
        }

        /** @return the end state's name in the row */
        public String displayName() {
            return megamek.client.ui.Messages.getString("Commander.intent.end." + name());
        }

        /** @return what it changes, for the tooltip */
        public String tooltip() {
            return megamek.client.ui.Messages.getString("Commander.intent.end." + name() + ".tooltip");
        }
    }

    /** The dials, in the order {@link Purpose} gives them. */
    public static final List<megamek.client.bot.princess.ChatCommands> DIALS = List.of(
          megamek.client.bot.princess.ChatCommands.CAUTION, megamek.client.bot.princess.ChatCommands.AVOID,
          megamek.client.bot.princess.ChatCommands.AGGRESSION, megamek.client.bot.princess.ChatCommands.MUTUAL_SUPPORT,
          megamek.client.bot.princess.ChatCommands.BRAVERY);

    /**
     * @return the dials CASPAR is to play by for a purpose and end state, each 0 to 10; empty with no purpose
     */
    public static java.util.Map<megamek.client.bot.princess.ChatCommands, Integer> dialsOf(Purpose purpose,
          EndState endState) {
        java.util.Map<megamek.client.bot.princess.ChatCommands, Integer> dials = new java.util.LinkedHashMap<>();
        if (purpose == Purpose.NONE) {
            return dials;
        }
        for (int index = 0; index < DIALS.size(); index++) {
            int value = purpose.dials[index];
            if (DIALS.get(index) == megamek.client.bot.princess.ChatCommands.BRAVERY) {
                value += endState.bravery;
            } else if (DIALS.get(index) == megamek.client.bot.princess.ChatCommands.AVOID) {
                value += endState.avoid;
            }
            dials.put(DIALS.get(index), Math.max(0, Math.min(10, value)));
        }
        return dials;
    }

    private volatile Purpose purposeChoice = Purpose.NONE;
    private volatile EndState endStateChoice = EndState.NONE;

    /** @return the force's purpose, as chosen */
    public Purpose getPurposeChoice() {
        return purposeChoice;
    }

    /** @param purpose the force's purpose */
    public void setPurposeChoice(Purpose purpose) {
        purposeChoice = purpose;
        changed();
    }

    /** @return the end state, as chosen */
    public EndState getEndStateChoice() {
        return endStateChoice;
    }

    /** @param endState the end state wanted */
    public void setEndStateChoice(EndState endState) {
        endStateChoice = endState;
        changed();
    }

    /** The loss thresholds offered, in percent of the force; 0 is none. */
    public static final List<Integer> THRESHOLDS = List.of(0, 25, 50, 75);

    private volatile String purpose = "";
    private volatile String endState = "";
    private volatile int lossThreshold;
    private volatile ContactRule contactRule = ContactRule.TURN_AND_FIRE;
    private volatile boolean thresholdRaised;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    /** @return the force's purpose, as the commander wrote it */
    public String getPurpose() {
        return purpose;
    }

    /** @param purpose the force's purpose */
    public void setPurpose(@Nullable String purpose) {
        this.purpose = (purpose == null) ? "" : purpose.trim();
        changed();
    }

    /** @return the end state the commander wants */
    public String getEndState() {
        return endState;
    }

    /** @param endState the end state the commander wants */
    public void setEndState(@Nullable String endState) {
        this.endState = (endState == null) ? "" : endState.trim();
        changed();
    }

    /** @return the share of the force lost, in percent, at which it is to withdraw; 0 for none */
    public int getLossThreshold() {
        return lossThreshold;
    }

    /** @param percent the share of the force lost at which it is to withdraw; 0 for none */
    public void setLossThreshold(int percent) {
        lossThreshold = Math.max(0, Math.min(100, percent));
        thresholdRaised = false;
        changed();
    }

    /** @return the force's contact rule */
    public ContactRule getContactRule() {
        return contactRule;
    }

    /** @param rule the force's contact rule */
    public void setContactRule(ContactRule rule) {
        contactRule = rule;
        changed();
    }

    /**
     * @param units the force: every unit it started with, those lost too
     *
     * @return the share lost, in percent: destroyed, or crippled so it must withdraw
     */
    public static int lossesOf(List<Entity> units) {
        if (units.isEmpty()) {
            return 0;
        }
        long lost = units.stream().filter(unit -> unit.isDestroyed() || unit.isDoomed() || unit.isCrippled(true))
              .count();
        return (int) Math.round((100.0 * lost) / units.size());
    }

    /**
     * Tells once that the force has lost its threshold.
     *
     * @param game the game
     * @param side whose force it is
     *
     * @return the losses, in percent, the first time they reach the threshold; -1 otherwise
     */
    public int thresholdReachedNow(Game game, CommanderSide side) {
        if ((lossThreshold <= 0) || thresholdRaised) {
            return -1;
        }
        List<Entity> force = new java.util.ArrayList<>(game.getEntitiesVector());
        force.addAll(game.getOutOfGameEntitiesVector());
        int losses = lossesOf(force.stream().filter(side::isOwnUnit).toList());
        if (losses >= lossThreshold) {
            thresholdRaised = true;
            return losses;
        }
        return -1;
    }

    /** @param listener called after any of it changes */
    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }
}
