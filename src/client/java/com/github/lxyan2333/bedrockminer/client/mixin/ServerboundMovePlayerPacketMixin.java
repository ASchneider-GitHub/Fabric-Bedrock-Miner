package com.github.lxyan2333.bedrockminer.client.mixin;

import com.github.lxyan2333.bedrockminer.client.breaking.BlockPlacer;
import kotlin.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While {@link BlockPlacer#forcedRotation} is set, overrides the rotation of every movement packet the
 * client sends, so normal movement packets don't undo the look direction needed to place a piston.
 */
@Mixin(ServerboundMovePlayerPacket.class)
public abstract class ServerboundMovePlayerPacketMixin {
    @Shadow @Final protected boolean hasRot;
    @Shadow @Final @Mutable protected float yRot;
    @Shadow @Final @Mutable protected float xRot;

    @Inject(method = "<init>(DDDFFZZZZ)V", at = @At("RETURN"))
    private void bedrockMiner$forceRotation(CallbackInfo ci) {
        Pair<Float, Float> rotation = BlockPlacer.forcedRotation;
        if (hasRot && rotation != null && Minecraft.getInstance().isSameThread()) {
            this.yRot = rotation.getFirst();
            this.xRot = rotation.getSecond();
        }
    }
}
