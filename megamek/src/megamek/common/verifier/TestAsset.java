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
package megamek.common.verifier;

import megamek.common.battlefieldSupport.BFSSpecial;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;

/**
 * Explicit design verification for ground Battlefield Support Assets. File loading only validates the file format.
 */
public class TestAsset extends TestEntity {

    private final BattlefieldSupportAsset asset;

    public TestAsset(BattlefieldSupportAsset asset, TestEntityOption options, String fileString) {
        super(options, null, null);
        this.asset = asset;
        this.fileString = fileString;
    }

    @Override
    public BattlefieldSupportAsset getEntity() {
        return asset;
    }

    @Override
    public boolean correctEntity(StringBuffer buff, int ammoTechLvl) {
        if (skip()) {
            return true;
        }
        boolean correct = true;
        for (BFSSpecial special : asset.getSpecials()) {
            if (special.knownType().filter(type -> !type.isAllowedFor(asset.getAssetType())).isPresent()) {
                buff.append(special.displayString()).append(" is not allowed for ")
                      .append(asset.getAssetType().displayName()).append(" assets.\n");
                correct = false;
            }
        }
        return correct;
    }

    @Override
    public StringBuffer printEntity() {
        StringBuffer buff = new StringBuffer(getName()).append("\n");
        buff.append("Found in: ").append(fileString).append("\n");
        buff.append("Specials: ").append(asset.getSpecialsDisplay()).append("\n");
        correctEntity(buff);
        return buff;
    }

    @Override
    public String getName() {
        return "Battlefield Support Asset: " + asset.getDisplayName();
    }

    @Override
    public boolean isTank() {
        return false;
    }

    @Override
    public boolean isMek() {
        return false;
    }

    @Override
    public boolean isAero() {
        return false;
    }

    @Override
    public boolean isSmallCraft() {
        return false;
    }

    @Override
    public boolean isAdvancedAerospace() {
        return false;
    }

    @Override
    public boolean isProtoMek() {
        return false;
    }

    @Override
    public double getWeightControls() {
        return 0;
    }

    @Override
    public double getWeightMisc() {
        return 0;
    }

    @Override
    public double getWeightHeatSinks() {
        return 0;
    }

    @Override
    public double getWeightEngine() {
        return 0;
    }

    @Override
    public double getWeightStructure() {
        return 0;
    }

    @Override
    public double getWeightArmor() {
        return 0;
    }

    @Override
    public double getWeightPowerAmp() {
        return 0;
    }

    @Override
    public boolean hasDoubleHeatSinks() {
        return false;
    }

    @Override
    public int getCountHeatSinks() {
        return 0;
    }

    @Override
    public String printWeightMisc() {
        return "";
    }

    @Override
    public String printWeightControls() {
        return "";
    }

    @Override
    public String printWeightStructure() {
        return "";
    }

    @Override
    public String printWeightArmor() {
        return "";
    }
}
