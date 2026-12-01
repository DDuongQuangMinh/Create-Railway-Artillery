package com.dduongquangminh.railway_artillery.content.mount;

import rbasamoyai.createbigcannons.cannon_control.contraption.AbstractMountedCannonContraption;

import java.util.List;

public interface ITrainCannonCarrier {
    List<AbstractMountedCannonContraption> railwayArtillery$getPendingCannons();
    void railwayArtillery$clearPendingCannons();
}