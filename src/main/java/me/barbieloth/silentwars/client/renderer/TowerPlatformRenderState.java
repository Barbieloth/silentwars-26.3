package me.barbieloth.silentwars.client.renderer;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;

public class TowerPlatformRenderState
        extends BlockEntityRenderState {

    public final ItemStackRenderState[] antennas =
            new ItemStackRenderState[8];
    public final int[] azimuths = new int[8];
    public int antennaSlots;

    public TowerPlatformRenderState() {

        for (int i = 0; i < antennas.length; i++) {

            antennas[i] = new ItemStackRenderState();
        }
    }
}